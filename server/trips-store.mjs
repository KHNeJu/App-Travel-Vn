import { randomBytes, randomUUID } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

const ROLES = new Set(['owner', 'editor', 'viewer']);
const MAX_TRIPS_PER_OWNER = 50;
const MAX_MEMBERS_PER_TRIP = 20;
const MAX_ACTIVE_INVITES_PER_TRIP = 10;
const DEFAULT_INVITE_TTL_MS = 72 * 60 * 60 * 1000;
const MAX_INVITE_TTL_MS = 30 * 24 * 60 * 60 * 1000;

export class ApiError extends Error {
  constructor(status, message, extra = undefined) {
    super(message);
    this.status = status;
    this.extra = extra;
  }
}

function cleanString(value, maxLen, fallback = '') {
  if (typeof value !== 'string') return fallback;
  return value.replace(/\p{Cc}/gu, '').trim().slice(0, maxLen);
}

function normalizeTripData(rawData) {
  if (!rawData || typeof rawData !== 'object' || Array.isArray(rawData)) {
    return {
      title: 'Chuyến đi mới',
      destination: 'Việt Nam',
      days: 3,
      people: 1,
      budget: 0,
      interests: '',
      startAt: 0,
      stops: [],
      manual: false,
      plans: {},
      done: {},
      expenses: [],
      packing: [],
      memberNames: [],
      lodging: {},
      coords: {},
    };
  }
  const title = cleanString(rawData.title, 100) || 'Chuyến đi mới';
  const destination = cleanString(rawData.destination, 80) || title;
  const days = Math.max(1, Math.min(30, Number.isFinite(Number(rawData.days)) ? Math.round(Number(rawData.days)) : 3));
  const people = Math.max(1, Math.min(31, Number.isFinite(Number(rawData.people)) ? Math.round(Number(rawData.people)) : 1));
  const budget = Math.max(0, Math.min(10_000_000_000, Number.isFinite(Number(rawData.budget)) ? Math.round(Number(rawData.budget)) : 0));
  const startAt = Number.isFinite(Number(rawData.startAt)) && Number(rawData.startAt) >= 0 ? Math.round(Number(rawData.startAt)) : 0;
  const stops = Array.isArray(rawData.stops)
    ? rawData.stops.filter(s => typeof s === 'string' && s.trim()).slice(0, 100).map(s => cleanString(s, 140))
    : [];
  const plans = rawData.plans && typeof rawData.plans === 'object' && !Array.isArray(rawData.plans) ? rawData.plans : {};
  const done = rawData.done && typeof rawData.done === 'object' && !Array.isArray(rawData.done) ? rawData.done : {};
  const expenses = Array.isArray(rawData.expenses) ? rawData.expenses.slice(0, 500) : [];
  const packing = Array.isArray(rawData.packing) ? rawData.packing.slice(0, 200) : [];
  const memberNames = Array.isArray(rawData.memberNames)
    ? rawData.memberNames.filter(n => typeof n === 'string').slice(0, 31).map(n => cleanString(n, 40))
    : [];
  const lodging = rawData.lodging && typeof rawData.lodging === 'object' && !Array.isArray(rawData.lodging) ? rawData.lodging : {};
  const coords = rawData.coords && typeof rawData.coords === 'object' && !Array.isArray(rawData.coords) ? rawData.coords : {};
  return {
    title,
    destination,
    days,
    people,
    budget,
    interests: cleanString(rawData.interests, 160),
    startAt,
    stops,
    manual: Boolean(rawData.manual),
    plans,
    done,
    expenses,
    packing,
    memberNames,
    lodging,
    coords,
  };
}

function generateInviteCode() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const bytes = randomBytes(8);
  let code = '';
  for (let i = 0; i < 8; i++) code += alphabet[bytes[i] % alphabet.length];
  return code;
}

export class TripsStore {
  constructor(filePath = null, nowFn = () => Date.now()) {
    this.filePath = filePath;
    this.now = nowFn;
    this.state = { trips: {}, invites: {} };
    this._load();
  }

  _load() {
    if (!this.filePath) return;
    try {
      if (fs.existsSync(this.filePath)) {
        const parsed = JSON.parse(fs.readFileSync(this.filePath, 'utf8'));
        if (parsed && typeof parsed === 'object') {
          this.state = {
            trips: parsed.trips && typeof parsed.trips === 'object' ? parsed.trips : {},
            invites: parsed.invites && typeof parsed.invites === 'object' ? parsed.invites : {},
          };
        }
      }
    } catch {
      this.state = { trips: {}, invites: {} };
    }
  }

  _save() {
    if (!this.filePath) return;
    const dir = path.dirname(this.filePath);
    fs.mkdirSync(dir, { recursive: true });
    const tmp = this.filePath + '.tmp.' + process.pid + '.' + randomBytes(4).toString('hex');
    fs.writeFileSync(tmp, JSON.stringify(this.state, null, 2), 'utf8');
    fs.renameSync(tmp, this.filePath);
  }

  stats() {
    return {
      tripsCount: Object.keys(this.state.trips).length,
      invitesCount: Object.keys(this.state.invites).length,
      persistent: Boolean(this.filePath),
    };
  }

  _viewTrip(trip, uid) {
    const member = trip.members[uid];
    const members = Object.values(trip.members).map(m => ({
      uid: m.uid,
      name: m.name,
      email: m.email || '',
      role: m.role,
      joinedAt: m.joinedAt,
    }));
    const activeInvites = Object.values(this.state.invites)
      .filter(inv => inv.tripId === trip.id && !inv.revoked && inv.expiresAt > this.now())
      .map(inv => ({ code: inv.code, role: inv.role, expiresAt: inv.expiresAt, createdAt: inv.createdAt }));
    return {
      id: trip.id,
      version: trip.version,
      role: member ? member.role : null,
      ownerUid: trip.ownerUid,
      createdAt: trip.createdAt,
      updatedAt: trip.updatedAt,
      updatedBy: trip.updatedBy,
      data: trip.data,
      members,
      invites: member?.role === 'owner' ? activeInvites : [],
    };
  }

  _requireTrip(tripId) {
    const trip = this.state.trips[tripId];
    if (!trip) throw new ApiError(404, 'Không tìm thấy chuyến đi.');
    return trip;
  }

  _requireMember(trip, uid) {
    const member = trip.members[uid];
    if (!member) throw new ApiError(403, 'Bạn không có quyền truy cập chuyến đi này.');
    return member;
  }

  listTrips(user) {
    return Object.values(this.state.trips)
      .filter(trip => Boolean(trip.members[user.uid]))
      .sort((a, b) => b.updatedAt - a.updatedAt)
      .map(trip => this._viewTrip(trip, user.uid));
  }

  getTrip(user, tripId) {
    const trip = this._requireTrip(tripId);
    this._requireMember(trip, user.uid);
    return this._viewTrip(trip, user.uid);
  }

  createTrip(user, payload) {
    const ownedCount = Object.values(this.state.trips).filter(t => t.ownerUid === user.uid).length;
    if (ownedCount >= MAX_TRIPS_PER_OWNER) {
      throw new ApiError(429, `Đã đạt giới hạn tối đa ${MAX_TRIPS_PER_OWNER} chuyến đi cho mỗi tài khoản.`);
    }
    const requestedId = cleanString(payload?.id, 64);
    const id = requestedId && /^[A-Za-z0-9_-]{6,64}$/.test(requestedId) && !this.state.trips[requestedId]
      ? requestedId
      : randomUUID();
    const now = this.now();
    const trip = {
      id,
      ownerUid: user.uid,
      version: 1,
      createdAt: now,
      updatedAt: now,
      updatedBy: user.uid,
      data: normalizeTripData(payload?.data ?? payload),
      members: {
        [user.uid]: {
          uid: user.uid,
          name: cleanString(user.name, 60) || 'Chủ chuyến',
          email: cleanString(user.email, 120),
          role: 'owner',
          joinedAt: now,
        },
      },
    };
    this.state.trips[id] = trip;
    this._save();
    return this._viewTrip(trip, user.uid);
  }

  updateTrip(user, tripId, payload) {
    const trip = this._requireTrip(tripId);
    const member = this._requireMember(trip, user.uid);
    if (member.role !== 'owner' && member.role !== 'editor') {
      throw new ApiError(403, 'Tài khoản chỉ có quyền xem, không thể chỉnh sửa chuyến đi.');
    }
    const expectedVersion = payload?.version;
    if (!Number.isInteger(expectedVersion) || expectedVersion < 1) {
      throw new ApiError(400, 'Cần gửi version hiện tại của chuyến đi để chống ghi đè.');
    }
    if (expectedVersion !== trip.version) {
      throw new ApiError(409, 'Chuyến đi đã được thành viên khác cập nhật. Hãy tải bản mới nhất trước khi lưu.', {
        code: 'VERSION_CONFLICT',
        currentVersion: trip.version,
        trip: this._viewTrip(trip, user.uid),
      });
    }
    trip.data = normalizeTripData(payload?.data ?? payload);
    trip.version += 1;
    trip.updatedAt = this.now();
    trip.updatedBy = user.uid;
    this._save();
    return this._viewTrip(trip, user.uid);
  }

  deleteTrip(user, tripId) {
    const trip = this._requireTrip(tripId);
    const member = this._requireMember(trip, user.uid);
    if (member.role !== 'owner') {
      throw new ApiError(403, 'Chỉ chủ chuyến mới được xóa chuyến đi.');
    }
    delete this.state.trips[tripId];
    for (const [code, inv] of Object.entries(this.state.invites)) {
      if (inv.tripId === tripId) delete this.state.invites[code];
    }
    this._save();
    return { deleted: true, id: tripId };
  }

  createInvite(user, tripId, payload = {}) {
    const trip = this._requireTrip(tripId);
    const member = this._requireMember(trip, user.uid);
    if (member.role !== 'owner') {
      throw new ApiError(403, 'Chỉ chủ chuyến mới được tạo mã mời.');
    }
    const role = payload?.role === 'viewer' ? 'viewer' : 'editor';
    const ttlMs = Number.isFinite(Number(payload?.ttlMs))
      ? Math.max(60_000, Math.min(MAX_INVITE_TTL_MS, Math.round(Number(payload.ttlMs))))
      : DEFAULT_INVITE_TTL_MS;
    const now = this.now();
    const activeCount = Object.values(this.state.invites)
      .filter(inv => inv.tripId === tripId && !inv.revoked && inv.expiresAt > now).length;
    if (activeCount >= MAX_ACTIVE_INVITES_PER_TRIP) {
      throw new ApiError(429, 'Đã đạt giới hạn mã mời đang hoạt động cho chuyến này. Hãy thu hồi bớt mã cũ.');
    }
    let code = generateInviteCode();
    while (this.state.invites[code]) code = generateInviteCode();
    const invite = {
      code,
      tripId,
      role,
      createdBy: user.uid,
      createdAt: now,
      expiresAt: now + ttlMs,
      revoked: false,
    };
    this.state.invites[code] = invite;
    this._save();
    return { code: invite.code, tripId, role: invite.role, expiresAt: invite.expiresAt, createdAt: invite.createdAt };
  }

  revokeInvite(user, tripId, rawCode) {
    const trip = this._requireTrip(tripId);
    const member = this._requireMember(trip, user.uid);
    if (member.role !== 'owner') {
      throw new ApiError(403, 'Chỉ chủ chuyến mới được thu hồi mã mời.');
    }
    const code = cleanString(rawCode, 16).toUpperCase();
    const inv = this.state.invites[code];
    if (!inv || inv.tripId !== tripId) throw new ApiError(404, 'Không tìm thấy mã mời.');
    inv.revoked = true;
    inv.revokedAt = this.now();
    this._save();
    return { revoked: true, code };
  }

  joinByInvite(user, rawCode) {
    const code = cleanString(rawCode, 16).toUpperCase();
    const inv = this.state.invites[code];
    if (!inv) throw new ApiError(404, 'Mã mời không tồn tại.');
    if (inv.revoked) throw new ApiError(410, 'Mã mời đã bị chủ chuyến thu hồi.');
    if (inv.expiresAt <= this.now()) throw new ApiError(410, 'Mã mời đã hết hạn.');
    const trip = this.state.trips[inv.tripId];
    if (!trip) throw new ApiError(404, 'Chuyến đi không còn tồn tại.');

    if (!trip.members[user.uid]) {
      if (Object.keys(trip.members).length >= MAX_MEMBERS_PER_TRIP) {
        throw new ApiError(409, `Chuyến đi đã đạt tối đa ${MAX_MEMBERS_PER_TRIP} thành viên.`);
      }
      trip.members[user.uid] = {
        uid: user.uid,
        name: cleanString(user.name, 60) || cleanString(user.email, 60) || 'Thành viên mới',
        email: cleanString(user.email, 120),
        role: inv.role,
        joinedAt: this.now(),
      };
      trip.version += 1;
      trip.updatedAt = this.now();
      trip.updatedBy = user.uid;
      this._save();
    }
    return this._viewTrip(trip, user.uid);
  }

  updateMemberRole(user, tripId, targetUid, newRole) {
    const trip = this._requireTrip(tripId);
    const caller = this._requireMember(trip, user.uid);
    if (caller.role !== 'owner') {
      throw new ApiError(403, 'Chỉ chủ chuyến mới được thay đổi quyền thành viên.');
    }
    if (!ROLES.has(newRole)) throw new ApiError(400, 'Quyền không hợp lệ (owner, editor, viewer).');
    const target = trip.members[targetUid];
    if (!target) throw new ApiError(404, 'Không tìm thấy thành viên trong chuyến.');
    if (targetUid === user.uid && newRole !== 'owner') {
      throw new ApiError(400, 'Hãy chuyển quyền chủ chuyến cho người khác trước khi hạ quyền.');
    }
    if (newRole === 'owner' && targetUid !== user.uid) {
      caller.role = 'editor';
      target.role = 'owner';
      trip.ownerUid = targetUid;
    } else {
      target.role = newRole;
    }
    trip.version += 1;
    trip.updatedAt = this.now();
    trip.updatedBy = user.uid;
    this._save();
    return this._viewTrip(trip, user.uid);
  }

  removeOrLeaveMember(user, tripId, targetUid) {
    const trip = this._requireTrip(tripId);
    const caller = this._requireMember(trip, user.uid);
    const target = trip.members[targetUid];
    if (!target) throw new ApiError(404, 'Không tìm thấy thành viên trong chuyến.');

    const isSelf = targetUid === user.uid;
    if (!isSelf && caller.role !== 'owner') {
      throw new ApiError(403, 'Chỉ chủ chuyến mới có quyền xóa thành viên khác.');
    }
    if (isSelf && caller.role === 'owner') {
      const others = Object.values(trip.members)
        .filter(m => m.uid !== user.uid)
        .sort((a, b) => a.joinedAt - b.joinedAt);
      if (others.length === 0) {
        return this.deleteTrip(user, tripId);
      }
      others[0].role = 'owner';
      trip.ownerUid = others[0].uid;
    }
    delete trip.members[targetUid];
    trip.version += 1;
    trip.updatedAt = this.now();
    trip.updatedBy = user.uid;
    this._save();
    return isSelf ? { left: true, tripId } : this._viewTrip(trip, user.uid);
  }

  deleteAccountData(user) {
    let deletedTrips = 0;
    let transferredTrips = 0;
    let leftTrips = 0;
    for (const trip of Object.values(this.state.trips)) {
      if (!trip.members[user.uid]) continue;
      if (trip.ownerUid === user.uid) {
        const others = Object.values(trip.members)
          .filter(m => m.uid !== user.uid)
          .sort((a, b) => a.joinedAt - b.joinedAt);
        if (others.length === 0) {
          delete this.state.trips[trip.id];
          for (const [code, inv] of Object.entries(this.state.invites)) {
            if (inv.tripId === trip.id) delete this.state.invites[code];
          }
          deletedTrips++;
        } else {
          // Transfer ownership safely so other members never lose shared trip data!
          others[0].role = 'owner';
          trip.ownerUid = others[0].uid;
          delete trip.members[user.uid];
          trip.version += 1;
          trip.updatedAt = this.now();
          trip.updatedBy = others[0].uid;
          transferredTrips++;
        }
      } else {
        delete trip.members[user.uid];
        trip.version += 1;
        trip.updatedAt = this.now();
        trip.updatedBy = user.uid;
        leftTrips++;
      }
    }
    this._save();
    return { deleted: true, deletedTrips, transferredTrips, leftTrips };
  }
}
