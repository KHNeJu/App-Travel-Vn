package vn.travelvn.app;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Màn quản lý Thành viên & Nhóm chuyến đi (T1, T3, T4):
 * - Danh sách thành viên kèm quyền (Chủ chuyến / Thành viên / Chỉ xem), đổi tên cục bộ
 * - Tạo mã mời 8 ký tự, sao chép / chia sẻ, thu hồi mã mời
 * - Nhập mã tham gia chuyến đi nhóm
 * - Đổi quyền thành viên, xóa thành viên hoặc rời chuyến, xử lý xung đột phiên bản (409)
 */
final class TripGroupDialog {

    static void showMembersSheet(MainActivity host, MainActivity.Trip selected, Runnable onChanged) {
        ScrollView scroll = new ScrollView(host);
        LinearLayout sheet = host.column();
        sheet.setPadding(host.dp(18), dp(host, 8), host.dp(18), dp(host, 12));
        scroll.addView(sheet);

        TravelDb.SyncMetaRow meta = host.tripRepository.loadSyncMeta(selected.id());
        boolean onlineReady = TravelCloud.available(host) && !selected.id().isEmpty();

        // 1. Sync & Invite banner
        LinearLayout statusCard = host.card(sheet, MainActivity.TINT);
        String syncTitle;
        if (meta != null && "conflict".equals(meta.syncState())) {
            syncTitle = "⚠️ Xung đột phiên bản · Bấm Đồng bộ để xử lý";
        } else if (meta != null && !meta.cloudId().isEmpty()) {
            syncTitle = "☁️ Đã đồng bộ nhóm (v" + meta.version() + " · " + roleLabel(meta.role()) + ")";
        } else if (onlineReady) {
            syncTitle = "☁️ Sẵn sàng đồng bộ chuyến đi lên nhóm";
        } else {
            syncTitle = "📡 Chế độ ngoại tuyến · Có thể tạo mã mời mẫu hoặc kết nối server";
        }
        host.line(statusCard, syncTitle, 13, MainActivity.NAVY, true);
        if (meta != null && !meta.inviteCode().isEmpty()) {
            host.gap(statusCard, 6);
            LinearLayout codeRow = host.row();
            codeRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView codeView = host.line(codeRow, "Mã mời: " + meta.inviteCode(), 15, MainActivity.BLUE, true);
            codeView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView copyBtn = host.action(host.getString(R.string.dialog_copy_code), MainActivity.WHITE, MainActivity.BLUE, () -> {
                ClipboardManager cm = (ClipboardManager) host.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Mã mời Travel VN", meta.inviteCode()));
                host.notifyUser(host.getString(R.string.toast_copied_invite_code, meta.inviteCode()));
            });
            copyBtn.setMinHeight(dp(host, 34));
            copyBtn.setTextSize(12);
            codeRow.addView(copyBtn);
            statusCard.addView(codeRow);
        }

        // 2. Invite & Sync quick action buttons
        host.gap(statusCard, 8);
        LinearLayout topBtns = host.row();
        TextView inviteBtn = host.action("🔗 Tạo mã mời", MainActivity.BLUE, MainActivity.WHITE, () ->
                openCreateInviteDialog(host, selected, onChanged));
        inviteBtn.setMinHeight(dp(host, 38));
        inviteBtn.setTextSize(12);
        topBtns.addView(inviteBtn, new LinearLayout.LayoutParams(0, -2, 1));

        TextView joinBtn = host.action("Nhập mã tham gia", MainActivity.WHITE, MainActivity.NAVY, () ->
                openJoinByCodeDialog(host, onChanged));
        joinBtn.setMinHeight(dp(host, 38));
        joinBtn.setTextSize(12);
        LinearLayout.LayoutParams joinLp = new LinearLayout.LayoutParams(0, -2, 1);
        joinLp.setMarginStart(dp(host, 8));
        topBtns.addView(joinBtn, joinLp);
        statusCard.addView(topBtns);

        if (meta != null && !meta.inviteCode().isEmpty()) {
            host.gap(statusCard, 6);
            TextView revokeBtn = host.action("Thu hồi mã mời " + meta.inviteCode(), MainActivity.WHITE, MainActivity.RED, () -> {
                if (onlineReady) {
                    host.notifyUser(host.getString(R.string.toast_revoking_invite));
                    new Thread(() -> {
                        GroupSyncClient.SyncOutcome out = GroupSyncClient.revokeInvite(host, host.tripRepository, selected.id(), meta.inviteCode());
                        host.runOnUiThread(() -> {
                            host.notifyUser(out.message());
                            if (out.ok() && onChanged != null) onChanged.run();
                        });
                    }, "travel-revoke-invite").start();
                } else {
                    host.tripRepository.saveSyncMeta(new TravelDb.SyncMetaRow(
                            selected.id(), meta.cloudId(), meta.version(), meta.role(),
                            meta.syncState(), "", meta.membersJson(), meta.lastSyncedAt()));
                    host.notifyUser(host.getString(R.string.toast_revoked_demo_invite));
                    if (onChanged != null) onChanged.run();
                }
            });
            revokeBtn.setMinHeight(dp(host, 34));
            revokeBtn.setTextSize(12);
            statusCard.addView(revokeBtn);
        }

        // 3. Cloud members (with roles) if synced
        JSONArray cloudMembers = parseArray(meta != null ? meta.membersJson() : "[]");
        if (cloudMembers.length() > 0) {
            host.gap(sheet, 8);
            host.line(sheet, "Thành viên nhóm trên Cloud (" + cloudMembers.length() + ")", 14, MainActivity.NAVY, true);
            host.gap(sheet, 6);
            String myRole = meta != null ? meta.role() : "owner";
            String myUid = TravelCloud.session(host).optString("uid",
                    host.storage.getString("localDeviceUid", ""));
            for (int i = 0; i < cloudMembers.length(); i++) {
                JSONObject m = cloudMembers.optJSONObject(i);
                if (m == null) continue;
                String mUid = m.optString("uid");
                String mName = m.optString("name", "Thành viên");
                String mRole = m.optString("role", "editor");
                boolean isMe = !myUid.isEmpty() && myUid.equals(mUid);

                LinearLayout rowCard = host.card(sheet, MainActivity.WHITE);
                LinearLayout row = host.row();
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout left = host.column();
                host.line(left, mName + (isMe ? " (Bạn)" : ""), 14, MainActivity.NAVY, true);
                host.line(left, roleLabel(mRole), 12, MainActivity.BLUE, false);
                row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
                if ("owner".equals(myRole) && !isMe) {
                    TextView roleBtn = host.action("Quyền ›", MainActivity.TINT, MainActivity.BLUE, () ->
                            openManageMemberDialog(host, selected, mUid, mName, mRole, onChanged));
                    roleBtn.setMinHeight(dp(host, 34));
                    roleBtn.setTextSize(12);
                    row.addView(roleBtn);
                } else if (isMe && !"owner".equals(myRole)) {
                    TextView leaveBtn = host.action("Rời chuyến", MainActivity.WHITE, MainActivity.RED, () ->
                            confirmRemoveOrLeave(host, selected, mUid, mName, true, onChanged));
                    leaveBtn.setMinHeight(dp(host, 34));
                    leaveBtn.setTextSize(12);
                    row.addView(leaveBtn);
                }
                rowCard.addView(row);
            }
        }

        // 4. Local trip member names (for expense splitting)
        host.gap(sheet, 8);
        String[] localNames = host.people(selected);
        host.line(sheet, "Danh sách chia chi tiêu (" + localNames.length + " người)", 14, MainActivity.NAVY, true);
        host.line(sheet, "Chạm vào tên để đổi tên hiển thị khi chia tiền", 12, MainActivity.MUTED, false);
        host.gap(sheet, 6);
        for (int i = 0; i < localNames.length; i++) {
            int idx = i;
            LinearLayout mCard = host.card(sheet, MainActivity.WHITE);
            LinearLayout r = host.row();
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView nView = host.line(r, (idx + 1) + ". " + localNames[idx], 14, MainActivity.NAVY, true);
            nView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView renameLabel = host.line(r, "Đổi tên ›", 12, MainActivity.MUTED, false);
            renameLabel.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
            mCard.addView(r);
            mCard.setOnClickListener(v -> host.renameMember(selected, idx, localNames));
        }

        AlertDialog.Builder dialog = new AlertDialog.Builder(host)
                .setTitle("Thành viên & Nhóm · " + selected.title())
                .setView(scroll)
                .setNegativeButton(R.string.dialog_close, null);
        if (!selected.id().isEmpty()) {
            dialog.setPositiveButton("↻ Đồng bộ ngay", (d, w) -> syncTripNow(host, selected, 0, onChanged));
        }
        dialog.show();
    }

    static void syncTripNow(MainActivity host, MainActivity.Trip selected, int forceVersion, Runnable onChanged) {
        if (selected == null || selected.id().isEmpty()) {
            host.notifyUser(host.getString(R.string.toast_sample_trip_local_only));
            return;
        }
        if (!TravelCloud.available(host)) {
            host.enqueuePendingSync(selected, "Chờ đồng bộ chuyến \"" + selected.title() + "\"");
            host.notifyUser(host.getString(R.string.toast_offline_queued));
            if (onChanged != null) onChanged.run();
            return;
        }
        host.notifyUser(host.getString(R.string.toast_syncing_trip, selected.title()));
        String[] names = host.people(selected);
        new Thread(() -> {
            GroupSyncClient.SyncOutcome out = GroupSyncClient.pushTrip(
                    host, host.storage, host.tripRepository, selected, names, forceVersion);
            if (!out.ok()) {
                long qId = host.tripRepository.enqueueSyncChange(selected.id(), "upsert_trip",
                        "Đồng bộ \"" + selected.title() + "\"", "{}");
                if (qId > 0) {
                    host.tripRepository.updateSyncQueueStatus(qId,
                            out.conflict() ? SyncQueueLogic.STATUS_CONFLICT : SyncQueueLogic.STATUS_FAILED,
                            1, out.message(), System.currentTimeMillis());
                }
            }
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                if (out.conflict()) {
                    showConflictDialog(host, selected, out, onChanged);
                    return;
                }
                host.notifyUser(out.message());
                if (onChanged != null) onChanged.run();
            });
        }, "travel-sync-push").start();
    }

    static void showConflictDialog(MainActivity host, MainActivity.Trip selected,
                                   GroupSyncClient.SyncOutcome conflict, Runnable onChanged) {
        new AlertDialog.Builder(host)
                .setTitle("⚠️ Xung đột phiên bản (v" + conflict.currentVersion() + ")")
                .setMessage("Thành viên khác đã cập nhật chuyến đi này trên máy chủ.\n\nBạn muốn tải bản mới nhất về hay ghi đè bằng bản trên thiết bị?")
                .setNegativeButton("Để sau", null)
                .setNeutralButton("Ghi đè bản trên máy", (d, w) ->
                        syncTripNow(host, selected, conflict.currentVersion(), onChanged))
                .setPositiveButton("Tải bản mới từ máy chủ", (d, w) -> {
                    if (conflict.trip() == null) {
                        host.notifyUser("Không có bản sao từ máy chủ.");
                        return;
                    }
                    try {
                        GroupSyncClient.applyCloudTripToLocal(host, host.storage, host.tripRepository, conflict.trip());
                        host.notifyUser("Đã cập nhật bản mới nhất (v" + conflict.currentVersion() + ").");
                        if (onChanged != null) onChanged.run();
                    } catch (JSONException error) {
                        host.notifyUser("Chưa áp dụng được bản mới từ máy chủ.");
                    }
                })
                .show();
    }

    static void openCreateInviteDialog(MainActivity host, MainActivity.Trip selected, Runnable onChanged) {
        String[] roleOptions = {"Thành viên (có quyền sửa lịch & chi tiêu)", "Chỉ xem (không được sửa)"};
        new AlertDialog.Builder(host)
                .setTitle("Tạo mã mời tham gia")
                .setItems(roleOptions, (d, which) -> {
                    String role = which == 1 ? "viewer" : "editor";
                    if (!TravelCloud.available(host) || selected.id().isEmpty()) {
                        String demoCode = "VN" + Integer.toHexString((selected.id() + System.currentTimeMillis()).hashCode())
                                .toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
                        if (demoCode.length() < 8) demoCode = (demoCode + "89ABCDEF").substring(0, 8);
                        else demoCode = demoCode.substring(0, 8);
                        TravelDb.SyncMetaRow prev = host.tripRepository.loadSyncMeta(selected.id());
                        host.tripRepository.saveSyncMeta(new TravelDb.SyncMetaRow(
                                selected.id(),
                                prev != null ? prev.cloudId() : "",
                                prev != null ? prev.version() : 1,
                                "owner", "local", demoCode,
                                prev != null ? prev.membersJson() : "[]",
                                System.currentTimeMillis()));
                        showInviteCodeResult(host, selected.title(), demoCode, role, true);
                        if (onChanged != null) onChanged.run();
                        return;
                    }
                    host.notifyUser("Đang tạo mã mời…");
                    String[] names = host.people(selected);
                    new Thread(() -> {
                        TravelDb.SyncMetaRow meta = host.tripRepository.loadSyncMeta(selected.id());
                        if (meta == null || meta.cloudId().isEmpty()) {
                            GroupSyncClient.SyncOutcome pushed = GroupSyncClient.pushTrip(
                                    host, host.storage, host.tripRepository, selected, names, 0);
                            if (!pushed.ok()) {
                                host.runOnUiThread(() -> host.notifyUser(pushed.message()));
                                return;
                            }
                        }
                        GroupSyncClient.SyncOutcome inv = GroupSyncClient.createInvite(host, host.tripRepository, selected.id(), role);
                        host.runOnUiThread(() -> {
                            if (host.isFinishing() || host.isDestroyed()) return;
                            if (!inv.ok()) {
                                host.notifyUser(inv.message());
                                return;
                            }
                            showInviteCodeResult(host, selected.title(), inv.message(), role, false);
                            if (onChanged != null) onChanged.run();
                        });
                    }, "travel-create-invite").start();
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private static void showInviteCodeResult(MainActivity host, String tripTitle, String code, String role, boolean offlineDemo) {
        String note = "Mã mời (" + roleLabel(role) + "):\n\n" + code
                + (offlineDemo ? "\n\n(Chế độ ngoại tuyến: hãy bật máy chủ đồng bộ để thành viên ở thiết bị khác tham gia thật.)"
                : "\n\nMã có hiệu lực trong 72 giờ. Gửi mã này cho thành viên để vào mục Chuyến đi → Nhập mã tham gia.");
        new AlertDialog.Builder(host)
                .setTitle(R.string.dialog_title_created_invite)
                .setMessage(note)
                .setNeutralButton(R.string.dialog_copy_code, (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) host.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Mã mời Travel VN", code));
                    host.notifyUser(host.getString(R.string.toast_copied_invite_code, code));
                })
                .setPositiveButton(R.string.dialog_share, (d, w) -> {
                    String shareText = "Mời bạn tham gia chuyến \"" + tripTitle + "\" trên Travel VN.\nMã mời: " + code;
                    host.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND)
                            .setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText), "Chia sẻ mã mời"));
                })
                .setNegativeButton(R.string.dialog_close, null)
                .show();
    }

    static void openJoinByCodeDialog(MainActivity host, Runnable onJoined) {
        LinearLayout box = host.column();
        box.setPadding(dp(host, 20), dp(host, 8), dp(host, 20), dp(host, 4));
        EditText input = host.field(box, "Nhập mã mời 8 ký tự (VD: K7P2M9QX)",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, 16);
        input.setFilters(new InputFilter[]{new InputFilter.AllCaps(), new InputFilter.LengthFilter(16)});
        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(R.string.dialog_title_join_invite)
                .setView(box)
                .setNegativeButton(R.string.dialog_cancel, null)
                .setPositiveButton("Tham gia", null)
                .create();
        dialog.setOnShowListener(ev -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String code = input.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
            if (code.length() < 4) {
                input.setError("Nhập mã mời hợp lệ");
                return;
            }
            if (!TravelCloud.available(host)) {
                input.setError("Cần kết nối máy chủ đồng bộ để tham gia nhóm.");
                return;
            }
            dialog.dismiss();
            host.notifyUser("Đang kiểm tra mã mời " + code + "…");
            new Thread(() -> {
                GroupSyncClient.SyncOutcome out = GroupSyncClient.joinByCode(host, code);
                host.runOnUiThread(() -> {
                    if (host.isFinishing() || host.isDestroyed()) return;
                    if (!out.ok() || out.trip() == null) {
                        host.notifyUser(out.message());
                        return;
                    }
                    try {
                        GroupSyncClient.applyCloudTripToLocal(host, host.storage, host.tripRepository, out.trip());
                        host.notifyUser("Đã tham gia chuyến \"" + out.trip().optJSONObject("data").optString("title") + "\"!");
                        if (onJoined != null) onJoined.run();
                    } catch (Exception error) {
                        host.notifyUser("Đã tham gia nhưng chưa lưu được bản cục bộ.");
                    }
                });
            }, "travel-join-invite").start();
        }));
        dialog.show();
    }

    private static void openManageMemberDialog(MainActivity host, MainActivity.Trip selected,
                                               String memberUid, String memberName, String currentRole,
                                               Runnable onChanged) {
        String[] opts = {"Đặt quyền Thành viên (Sửa)", "Đặt quyền Chỉ xem", "Chuyển quyền Chủ chuyến", "Xóa khỏi chuyến đi"};
        new AlertDialog.Builder(host)
                .setTitle(memberName + " · " + roleLabel(currentRole))
                .setItems(opts, (d, which) -> {
                    if (which == 3) {
                        confirmRemoveOrLeave(host, selected, memberUid, memberName, false, onChanged);
                        return;
                    }
                    String targetRole = which == 0 ? "editor" : (which == 1 ? "viewer" : "owner");
                    host.notifyUser("Đang cập nhật quyền…");
                    new Thread(() -> {
                        GroupSyncClient.SyncOutcome out = GroupSyncClient.updateMemberRole(
                                host, host.tripRepository, selected.id(), memberUid, targetRole);
                        host.runOnUiThread(() -> {
                            host.notifyUser(out.message());
                            if (out.ok() && onChanged != null) onChanged.run();
                        });
                    }, "travel-change-role").start();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private static void confirmRemoveOrLeave(MainActivity host, MainActivity.Trip selected,
                                             String memberUid, String memberName, boolean leavingSelf,
                                             Runnable onChanged) {
        new AlertDialog.Builder(host)
                .setTitle(leavingSelf ? "Rời khỏi chuyến đi?" : "Xóa thành viên?")
                .setMessage(leavingSelf
                        ? "Bạn sẽ rời khỏi chuyến \"" + selected.title() + "\" trên nhóm."
                        : "Xóa " + memberName + " khỏi chuyến \"" + selected.title() + "\"?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton(leavingSelf ? "Rời chuyến" : "Xóa", (d, w) -> new Thread(() -> {
                    GroupSyncClient.SyncOutcome out = GroupSyncClient.removeOrLeaveMember(
                            host, host.tripRepository, selected.id(), memberUid);
                    host.runOnUiThread(() -> {
                        host.notifyUser(out.message());
                        if (out.ok() && onChanged != null) onChanged.run();
                    });
                }, "travel-member-remove").start())
                .show();
    }

    /** S5 — Hiển thị hàng đợi đồng bộ ngoại tuyến từ SQLite, cho phép theo dõi trạng thái & gửi lại từng/tất cả thay đổi. */
    static void showSyncQueueDialog(MainActivity host, Runnable onChanged) {
        List<SyncQueueLogic.QueueItem> items = host.tripRepository.loadSyncQueue(false);
        ScrollView scroll = new ScrollView(host);
        LinearLayout sheet = host.column();
        sheet.setPadding(dp(host, 16), dp(host, 8), dp(host, 16), dp(host, 8));
        scroll.addView(sheet);

        int pendingCount = host.tripRepository.countPendingSyncQueue();
        LinearLayout header = host.card(sheet, MainActivity.TINT);
        host.line(header, pendingCount > 0
                ? "Có " + pendingCount + " thay đổi đang chờ hoặc cần gửi lại"
                : "Tất cả thay đổi đã được đồng bộ", 14, MainActivity.NAVY, true);
        host.line(header, TravelCloud.available(host)
                ? "Kết nối máy chủ sẵn sàng — bấm Gửi lại tất cả để đồng bộ."
                : "Đang ngoại tuyến — thay đổi được lưu an toàn trong SQLite.", 12, MainActivity.MUTED, false);

        if (items.isEmpty()) {
            host.line(sheet, "Hàng đợi đồng bộ đang trống.", 14, MainActivity.MUTED, false);
        } else {
            for (SyncQueueLogic.QueueItem item : items) {
                LinearLayout rowCard = host.card(sheet, MainActivity.WHITE);
                LinearLayout top = host.row();
                top.setGravity(Gravity.CENTER_VERTICAL);
                TextView title = host.line(top, item.summary().isEmpty() ? item.action() : item.summary(),
                        14, MainActivity.NAVY, true);
                title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                int badgeColor = switch (item.status()) {
                    case SyncQueueLogic.STATUS_DONE -> MainActivity.GREEN;
                    case SyncQueueLogic.STATUS_FAILED, SyncQueueLogic.STATUS_CONFLICT -> MainActivity.RED;
                    default -> MainActivity.BLUE;
                };
                TextView badge = host.line(top, SyncQueueLogic.statusLabel(item.status()), 12, badgeColor, true);
                badge.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
                rowCard.addView(top);
                if (item.attempts() > 0 || !item.lastError().isEmpty()) {
                    String metaLine = "Số lần thử: " + item.attempts()
                            + (item.lastError().isEmpty() ? "" : " · " + item.lastError());
                    host.line(rowCard, metaLine, 12, MainActivity.MUTED, false);
                }
                if (!SyncQueueLogic.STATUS_DONE.equals(item.status())) {
                    host.gap(rowCard, 6);
                    TextView retryOne = host.action("↻ Gửi lại mục này", MainActivity.TINT, MainActivity.BLUE, () ->
                            retryQueueItem(host, item, () -> {
                                if (onChanged != null) onChanged.run();
                                showSyncQueueDialog(host, onChanged);
                            }));
                    retryOne.setMinHeight(dp(host, 36));
                    retryOne.setTextSize(12);
                    rowCard.addView(retryOne);
                }
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(host)
                .setTitle("Hàng đợi đồng bộ (" + pendingCount + ")")
                .setView(scroll)
                .setNegativeButton("Đóng", null);
        if (pendingCount > 0) {
            builder.setPositiveButton("↻ Gửi lại tất cả", (d, w) -> retryAllPendingQueue(host, onChanged));
        }
        if (items.stream().anyMatch(i -> SyncQueueLogic.STATUS_DONE.equals(i.status()))) {
            builder.setNeutralButton("Dọn mục đã gửi", (d, w) -> {
                host.tripRepository.clearDoneSyncQueue();
                host.notifyUser("Đã dọn các mục đồng bộ xong.");
                if (onChanged != null) onChanged.run();
            });
        }
        builder.show();
    }

    static void retryAllPendingQueue(MainActivity host, Runnable onChanged) {
        if (!TravelCloud.available(host)) {
            host.notifyUser("Chưa kết nối được máy chủ đồng bộ. Kiểm tra mạng hoặc cấu hình máy chủ.");
            return;
        }
        host.notifyUser("Đang gửi lại các thay đổi đang chờ…");
        new Thread(() -> {
            SyncQueueLogic.BatchSummary summary = SyncQueueLogic.processAll(
                    host.tripRepository.asQueueStore(),
                    item -> sendQueuedTripItem(host, item),
                    System.currentTimeMillis());
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                String msg = "Đồng bộ hàng đợi xong: " + summary.succeeded() + " thành công"
                        + (summary.conflicts() > 0 ? ", " + summary.conflicts() + " xung đột" : "")
                        + (summary.failed() > 0 ? ", " + summary.failed() + " lỗi" : "") + ".";
                host.notifyUser(msg);
                if (onChanged != null) onChanged.run();
            });
        }, "travel-sync-queue-all").start();
    }

    static void retryQueueItem(MainActivity host, SyncQueueLogic.QueueItem item, Runnable onDone) {
        if (!TravelCloud.available(host)) {
            host.notifyUser("Đang ngoại tuyến — chưa thể gửi lại mục này.");
            return;
        }
        host.notifyUser("Đang gửi lại: " + item.summary() + "…");
        new Thread(() -> {
            SyncQueueLogic.SendResult res = SyncQueueLogic.processOne(
                    host.tripRepository.asQueueStore(),
                    it -> sendQueuedTripItem(host, it),
                    item,
                    System.currentTimeMillis());
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                host.notifyUser(res.message());
                if (onDone != null) onDone.run();
            });
        }, "travel-sync-queue-one").start();
    }

    private static SyncQueueLogic.SendResult sendQueuedTripItem(MainActivity host, SyncQueueLogic.QueueItem item) {
        if ("delete_trip".equals(item.action())) {
            String cloudId = item.tripId();
            try {
                JSONObject payload = new JSONObject(item.payloadJson() == null || item.payloadJson().isEmpty() ? "{}" : item.payloadJson());
                String fromPayload = payload.optString("cloudId", "").trim();
                if (!fromPayload.isEmpty()) cloudId = fromPayload;
            } catch (JSONException ignored) {}
            GroupSyncClient.SyncOutcome del = GroupSyncClient.deleteCloudTrip(host, cloudId);
            return new SyncQueueLogic.SendResult(del.ok(), del.conflict(), del.message());
        }
        MainActivity.Trip target = null;
        for (MainActivity.Trip t : new ArrayList<>(host.trips)) {
            if (item.tripId().equals(t.id())) {
                target = t;
                break;
            }
        }
        if (target == null) {
            return new SyncQueueLogic.SendResult(true, false, "Chuyến đi đã bị xóa khỏi thiết bị.");
        }
        GroupSyncClient.SyncOutcome out = GroupSyncClient.pushTrip(
                host, host.storage, host.tripRepository, target, host.people(target), 0);
        return new SyncQueueLogic.SendResult(out.ok(), out.conflict(), out.message());
    }

    static void pullAllTripsFromCloud(MainActivity host, Runnable onChanged) {
        if (!TravelCloud.available(host)) {
            host.notifyUser("Đang ngoại tuyến. Cấu hình máy chủ đồng bộ trong Menu → Kết nối máy chủ thử nghiệm.");
            return;
        }
        host.notifyUser("Đang tải danh sách chuyến đi từ Cloud…");
        new Thread(() -> {
            GroupSyncClient.SyncOutcome out = GroupSyncClient.pullAllCloudTrips(host, host.storage, host.tripRepository);
            host.runOnUiThread(() -> {
                if (host.isFinishing() || host.isDestroyed()) return;
                host.notifyUser(out.message());
                if (out.ok() && onChanged != null) onChanged.run();
            });
        }, "travel-pull-all-trips").start();
    }

    static String roleLabel(String role) {
        return switch (role == null ? "" : role) {
            case "owner" -> "Chủ chuyến";
            case "viewer" -> "Chỉ xem";
            default -> "Thành viên";
        };
    }

    private static JSONArray parseArray(String raw) {
        try { return new JSONArray(raw); }
        catch (JSONException error) { return new JSONArray(); }
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private TripGroupDialog() {}
}
