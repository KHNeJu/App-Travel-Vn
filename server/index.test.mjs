import assert from 'node:assert/strict';
import { once } from 'node:events';
import { test } from 'node:test';
import { createChatServer } from './index.mjs';

test('chat rejects unauthenticated requests and forwards grounded, contextual conversation', async (t) => {
  const token = 'test-travel-token-24-chars';
  const calls = [];
  const server = createChatServer({
    key: 'test-key', token, grounding: 'search-maps',
    callGemini: async (url, options) => {
      calls.push({ url, headers: options.headers, body: JSON.parse(options.body) });
      return Response.json({ candidates: [{
        content: { parts: [{ text: 'internal', thought: true }, { text: 'Gợi ý ghé Tràng An.' }] },
        groundingMetadata: {
          groundingChunks: [
            { maps: { title: 'Tràng An', uri: 'https://maps.google.com/?cid=123' } },
            { web: { title: 'Trang thông tin', uri: 'https://example.com/dia-diem' } },
            { web: { title: 'Unsafe', uri: 'javascript:alert(1)' } },
          ],
          searchEntryPoint: { renderedContent: '<div>Google Search</div>' },
        },
      }] });
    },
  }).listen(0, '127.0.0.1');
  t.after(() => server.close());
  await once(server, 'listening');
  const url = 'http://127.0.0.1:' + server.address().port + '/api/chat';
  const question = { role: 'user', text: 'Đi đâu?' };
  const post = (authorization, body) => fetch(url, {
    method: 'POST', headers: { authorization, 'Content-Type': 'application/json' }, body: JSON.stringify(body),
  });

  assert.equal((await post('Bearer invalid', { messages: [question] })).status, 401);
  assert.equal((await post('Bearer ' + token, { messages: [{ ...question, role: 'assistant' }] })).status, 400);
  assert.equal((await post('Bearer ' + token, { messages: [question], extra: 'x'.repeat(130000) })).status, 413);
  assert.equal(calls.length, 0);
  const reply = await post('Bearer ' + token, {
    context: 'Ninh Bình, 2 ngày\nNgày 2: 10:00 ghé Bái Đính',
    messages: [question, { role: 'assistant', text: 'Ghé Tràng An.' }, { role: 'user', text: 'Đi vào buổi nào?' }],
  });
  assert.equal(reply.status, 200);
  assert.deepEqual(await reply.json(), {
    text: 'Gợi ý ghé Tràng An.',
    sources: [
      { url: 'https://maps.google.com/?cid=123', title: 'Tràng An', kind: 'maps' },
      { url: 'https://example.com/dia-diem', title: 'Trang thông tin', kind: 'web' },
    ],
    searchHtml: '<div>Google Search</div>',
  });
  assert.equal(calls[0].headers['x-goog-api-key'], 'test-key');
  assert.deepEqual(calls[0].body.tools, [{ googleSearch: {} }, { googleMaps: {} }]);
  assert.deepEqual(calls[0].body.contents.map(turn => turn.role), ['user', 'model', 'user']);
  assert.match(calls[0].body.contents[0].parts[0].text, /Ninh Bình, 2 ngày/);
  assert.match(calls[0].body.contents[0].parts[0].text, /Ngày 2: 10:00 ghé Bái Đính/);
  assert.match(calls[0].body.systemInstruction.parts[0].text, /tra Google Search/);
});

test('places checks the Firebase project and returns scoped results with photo credits', async (t) => {
  const firebaseProject = 'travel-vn-test';
  const jwt = (project) => 'header.' + Buffer.from(JSON.stringify({
    aud: project, iss: 'https://securetoken.google.com/' + project, sub: 'user-1',
  })).toString('base64url') + '.signature';
  const calls = [];
  const server = createChatServer({
    placesKey: 'test-places-key', firebaseKey: 'test-firebase-key', firebaseProject,
    callGoogle: async (url, options) => {
      calls.push(url);
      if (url.includes('accounts:lookup')) {
        assert.equal(JSON.parse(options.body).idToken, jwt(firebaseProject));
        return Response.json({ users: [{ localId: 'user-1' }] });
      }
      assert.equal(options.headers['X-Goog-Api-Key'], 'test-places-key');
      if (url.endsWith(':searchText')) {
        assert.match(JSON.parse(options.body).textQuery, /quán cà phê tại khu vực Lâm Đồng/);
        return Response.json({ places: [{
          displayName: { text: 'Quán thử' }, formattedAddress: 'Lâm Đồng',
          googleMapsUri: 'https://maps.google.com/?cid=12',
          photos: [{ name: 'places/demo/photos/img', authorAttributions: [{ displayName: 'Tác giả' }] }],
        }] });
      }
      assert.match(url, /\/places\/demo\/photos\/img\/media\?/);
      return Response.json({ photoUri: 'https://lh3.googleusercontent.com/test-photo' });
    },
  }).listen(0, '127.0.0.1');
  t.after(() => server.close());
  await once(server, 'listening');
  const post = (token, body) => fetch('http://127.0.0.1:' + server.address().port + '/api/places', {
    method: 'POST', headers: { authorization: 'Bearer ' + token }, body: JSON.stringify(body),
  });
  const query = { province: 'Lâm Đồng', category: 'Cà phê' };
  assert.equal((await post(jwt('other-project'), query)).status, 401);
  assert.equal(calls.length, 0);
  assert.equal((await post(jwt(firebaseProject), { ...query, province: { trim: 'invalid' } })).status, 400);
  const response = await post(jwt(firebaseProject), query);
  assert.equal(response.status, 200);
  const result = await response.json();
  assert.deepEqual(result.places, [{
    title: 'Quán thử', address: 'Lâm Đồng', url: 'https://maps.google.com/?cid=12',
    photoUrl: 'https://lh3.googleusercontent.com/test-photo',
    authors: [{ displayName: 'Tác giả' }], attributions: [],
  }]);
  assert.doesNotMatch(JSON.stringify(result), /test-places-key|test-firebase-key/);
});

test('guest places search returns Google metadata even without photos, while chat stays protected', async (t) => {
  const range = { startPrice: { currencyCode: 'VND', units: '45000' } };
  const server = createChatServer({
    placesKey: 'test-places-key', publicPlaces: true,
    callGoogle: async (url, options) => {
      assert.match(url, /places:searchText$/);
      assert.equal(JSON.parse(options.body).textQuery, 'bún bò tại khu vực Huế, Việt Nam');
      assert.match(options.headers['X-Goog-FieldMask'], /places\.priceRange/);
      return Response.json({ places: [{
        displayName: { text: 'Quán thử' }, formattedAddress: 'Huế', googleMapsUri: 'https://maps.google.com/?cid=2',
        rating: 4.6, userRatingCount: 81, priceRange: range, priceLevel: 'PRICE_LEVEL_INEXPENSIVE',
        regularOpeningHours: { weekdayDescriptions: ['Thứ Hai: 08:00–17:00'] },
        websiteUri: 'https://example.org', nationalPhoneNumber: '0234 000 000',
      }] });
    },
  }).listen(0, '127.0.0.1');
  t.after(() => server.close());
  await once(server, 'listening');
  const post = (path, query) => fetch('http://127.0.0.1:' + server.address().port + path, {
    method: 'POST', body: JSON.stringify({ province: 'Huế', category: 'Tất cả', query }),
  });
  assert.equal((await post('/api/chat', '')).status, 401);
  assert.equal((await post('/api/places', 'x'.repeat(121))).status, 400);
  const result = await post('/api/places', 'bún bò');
  assert.equal(result.status, 200);
  assert.deepEqual((await result.json()).places, [{
    title: 'Quán thử', address: 'Huế', url: 'https://maps.google.com/?cid=2', authors: [], attributions: [],
    rating: 4.6, reviewCount: 81, priceRange: range, priceLevel: 'PRICE_LEVEL_INEXPENSIVE',
    hours: ['Thứ Hai: 08:00–17:00'], website: 'https://example.org', phone: '0234 000 000',
  }]);
});

test('places returns lat/lon coordinates and serves repeated queries from cache', async (t) => {
  let googleCalls = 0;
  const server = createChatServer({
    placesKey: 'test-places-key', publicPlaces: true,
    callGoogle: async (url, options) => {
      googleCalls++;
      assert.match(options.headers['X-Goog-FieldMask'], /places\.location/);
      return Response.json({ places: [{
        displayName: { text: 'Hồ Xuân Hương' }, formattedAddress: 'Đà Lạt',
        googleMapsUri: 'https://maps.google.com/?cid=99',
        location: { latitude: 11.941, longitude: 108.4498 },
      }] });
    },
  }).listen(0, '127.0.0.1');
  t.after(() => server.close());
  await once(server, 'listening');
  const query = () => fetch('http://127.0.0.1:' + server.address().port + '/api/places', {
    method: 'POST', body: JSON.stringify({ province: 'Đà Lạt', category: 'Tham quan', query: 'Hồ Xuân Hương' }),
  });
  const first = await query();
  assert.equal(first.status, 200);
  const body = await first.json();
  assert.equal(body.places[0].lat, 11.941);
  assert.equal(body.places[0].lon, 108.4498);
  const second = await query();
  assert.equal(second.status, 200);
  assert.deepEqual(await second.json(), body);
  assert.equal(googleCalls, 1);
});

test('health endpoint reports ok and trip store persistence survives server restart', async (t) => {
  const fs = await import('node:fs');
  const os = await import('node:os');
  const path = await import('node:path');
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'travel-vn-store-'));
  const storePath = path.join(dir, 'trips.json');
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));

  const token = 'test-token-for-sync-persistence-1234';
  const server1 = createChatServer({ token, storePath });
  await new Promise(resolve => server1.listen(0, '127.0.0.1', resolve));
  const url1 = `http://127.0.0.1:${server1.address().port}`;

  const health = await fetch(url1 + '/api/health');
  assert.equal(health.status, 200);
  const hBody = await health.json();
  assert.equal(hBody.ok, true);
  assert.equal(hBody.persistent, true);

  const created = await fetch(url1 + '/api/trips', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token, 'x-travel-user': 'u_huy', 'x-travel-name': 'Huy' },
    body: JSON.stringify({ title: 'Đà Lạt 3N', destination: 'Đà Lạt', days: 3, people: 4 }),
  });
  assert.equal(created.status, 201);
  const { trip } = await created.json();
  assert.equal(trip.version, 1);
  assert.equal(trip.role, 'owner');
  await new Promise(resolve => server1.close(resolve));

  // Restart a brand new server instance pointing at the same file
  const server2 = createChatServer({ token, storePath });
  await new Promise(resolve => server2.listen(0, '127.0.0.1', resolve));
  t.after(() => server2.close());
  const url2 = `http://127.0.0.1:${server2.address().port}`;

  const listed = await fetch(url2 + '/api/trips', {
    headers: { Authorization: 'Bearer ' + token, 'x-travel-user': 'u_huy' },
  });
  assert.equal(listed.status, 200);
  const { trips } = await listed.json();
  assert.equal(trips.length, 1);
  assert.equal(trips[0].id, trip.id);
  assert.equal(trips[0].data.destination, 'Đà Lạt');
});

test('cloud trips enforce access isolation, invites, revocation, expiry, RBAC, version conflict and safe account delete', async (t) => {
  let fakeNow = 1_700_000_000_000;
  const token = 'test-token-for-rbac-and-invites-9876';
  const server = createChatServer({ token, nowFn: () => fakeNow });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  t.after(() => server.close());
  const base = `http://127.0.0.1:${server.address().port}`;
  const asUser = (uid, name) => ({
    'Content-Type': 'application/json',
    Authorization: 'Bearer ' + token,
    'x-travel-user': uid,
    'x-travel-name': encodeURIComponent(name),
  });

  // 1. Huy creates trip
  const cRes = await fetch(base + '/api/trips', {
    method: 'POST',
    headers: asUser('u_huy', 'Huy'),
    body: JSON.stringify({ title: 'Nha Trang nhóm', destination: 'Nha Trang', days: 3, people: 3 }),
  });
  assert.equal(cRes.status, 201);
  const { trip } = await cRes.json();

  // 2. Outsider Sơn cannot read or edit
  const outsiderGet = await fetch(base + '/api/trips/' + trip.id, { headers: asUser('u_son', 'Sơn') });
  assert.equal(outsiderGet.status, 403);
  const outsiderPut = await fetch(base + '/api/trips/' + trip.id, {
    method: 'PUT',
    headers: asUser('u_son', 'Sơn'),
    body: JSON.stringify({ version: 1, data: { title: 'Hack' } }),
  });
  assert.equal(outsiderPut.status, 403);

  // 3. Owner creates editor invite & viewer invite; Sơn joins as editor
  const invEditorRes = await fetch(base + `/api/trips/${trip.id}/invites`, {
    method: 'POST',
    headers: asUser('u_huy', 'Huy'),
    body: JSON.stringify({ role: 'editor', ttlMs: 3600_000 }),
  });
  assert.equal(invEditorRes.status, 201);
  const { invite: editorInv } = await invEditorRes.json();

  const joinRes = await fetch(base + `/api/invites/${editorInv.code}/join`, {
    method: 'POST',
    headers: asUser('u_son', 'Sơn'),
  });
  assert.equal(joinRes.status, 200);
  const joined = (await joinRes.json()).trip;
  assert.equal(joined.role, 'editor');
  assert.equal(joined.members.length, 2);

  // 4. Revoked invite cannot be used
  const invRevokeRes = await fetch(base + `/api/trips/${trip.id}/invites`, {
    method: 'POST',
    headers: asUser('u_huy', 'Huy'),
    body: JSON.stringify({ role: 'viewer', ttlMs: 3600_000 }),
  });
  const { invite: viewerInv } = await invRevokeRes.json();
  const delInv = await fetch(base + `/api/trips/${trip.id}/invites/${viewerInv.code}`, {
    method: 'DELETE',
    headers: asUser('u_huy', 'Huy'),
  });
  assert.equal(delInv.status, 200);
  const joinRevoked = await fetch(base + `/api/invites/${viewerInv.code}/join`, {
    method: 'POST',
    headers: asUser('u_thinh', 'Thịnh'),
  });
  assert.equal(joinRevoked.status, 410);

  // 5. Expired invite cannot be used
  const invExpRes = await fetch(base + `/api/trips/${trip.id}/invites`, {
    method: 'POST',
    headers: asUser('u_huy', 'Huy'),
    body: JSON.stringify({ role: 'viewer', ttlMs: 60_000 }),
  });
  const { invite: expInv } = await invExpRes.json();
  fakeNow += 120_000;
  const joinExpired = await fetch(base + `/api/invites/${expInv.code}/join`, {
    method: 'POST',
    headers: asUser('u_thinh', 'Thịnh'),
  });
  assert.equal(joinExpired.status, 410);

  // 6. Optimistic concurrency: stale version returns 409 Conflict with latest trip
  const stalePut = await fetch(base + '/api/trips/' + trip.id, {
    method: 'PUT',
    headers: asUser('u_son', 'Sơn'),
    body: JSON.stringify({ version: 1, data: { title: 'Stale write' } }),
  });
  assert.equal(stalePut.status, 409);
  const conflictBody = await stalePut.json();
  assert.equal(conflictBody.code, 'VERSION_CONFLICT');
  assert.equal(conflictBody.currentVersion, joined.version);

  // Valid update with current version succeeds
  const validPut = await fetch(base + '/api/trips/' + trip.id, {
    method: 'PUT',
    headers: asUser('u_son', 'Sơn'),
    body: JSON.stringify({ version: joined.version, data: { title: 'Nha Trang nhóm đã sửa', destination: 'Nha Trang', days: 3, people: 3 } }),
  });
  assert.equal(validPut.status, 200);
  const updated = (await validPut.json()).trip;
  assert.equal(updated.version, joined.version + 1);

  // 7. Downgrade Sơn to viewer -> Sơn can no longer edit or delete
  const patchRole = await fetch(base + `/api/trips/${trip.id}/members/u_son`, {
    method: 'PATCH',
    headers: asUser('u_huy', 'Huy'),
    body: JSON.stringify({ role: 'viewer' }),
  });
  assert.equal(patchRole.status, 200);
  const afterRole = (await patchRole.json()).trip;
  const viewerEdit = await fetch(base + '/api/trips/' + trip.id, {
    method: 'PUT',
    headers: asUser('u_son', 'Sơn'),
    body: JSON.stringify({ version: afterRole.version, data: { title: 'Viewer edit' } }),
  });
  assert.equal(viewerEdit.status, 403);
  const viewerDel = await fetch(base + '/api/trips/' + trip.id, {
    method: 'DELETE',
    headers: asUser('u_son', 'Sơn'),
  });
  assert.equal(viewerDel.status, 403);

  // 8. Owner deletes account -> shared trip is transferred to Sơn instead of destroying Sơn's trip!
  const delAcc = await fetch(base + '/api/account/data', {
    method: 'DELETE',
    headers: asUser('u_huy', 'Huy'),
  });
  assert.equal(delAcc.status, 200);
  const delAccBody = await delAcc.json();
  assert.equal(delAccBody.transferredTrips, 1);

  const sonAfter = await fetch(base + '/api/trips/' + trip.id, { headers: asUser('u_son', 'Sơn') });
  assert.equal(sonAfter.status, 200);
  const sonTrip = (await sonAfter.json()).trip;
  assert.equal(sonTrip.role, 'owner');
  assert.equal(sonTrip.members.length, 1);
});
