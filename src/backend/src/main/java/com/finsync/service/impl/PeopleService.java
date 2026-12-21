package com.finsync.service.impl;

import com.finsync.exception.ApiException;
import com.finsync.security.SessionPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class PeopleService {
    private final JdbcTemplate db;
    private final GroupAccessSupport access;
    private final GroupServiceImpl groups;

    public record Request(UUID id, UUID personId, String name, String email, boolean incoming,
                          boolean accepted, UUID groupId, String groupName) {}

    @Transactional(readOnly = true)
    public List<Request> list(SessionPrincipal principal) {
        UUID me = access.requireActiveUser(principal).getId();
        return db.query("""
            SELECT r.id, u.id AS person, u.display_name, u.email, r.recipient_id = ? AS incoming,
                   r.accepted, r.group_id, g.name
            FROM people_requests r
            JOIN users u ON u.id = CASE WHEN r.sender_id = ? THEN r.recipient_id ELSE r.sender_id END
            LEFT JOIN groups g ON g.id = r.group_id
            WHERE (r.sender_id = ? OR r.recipient_id = ?)
              AND (r.group_id IS NULL OR r.created_at > now() - interval '24 hours')
            ORDER BY r.created_at DESC
            """, (rs, row) -> new Request(rs.getObject("id", UUID.class), rs.getObject("person", UUID.class),
                rs.getString("display_name"), rs.getString("email"), rs.getBoolean("incoming"),
                rs.getBoolean("accepted"), rs.getObject("group_id", UUID.class), rs.getString("name")), me, me, me, me);
    }

    public void send(SessionPrincipal principal, String email, UUID groupId) {
        UUID me = access.requireActiveUser(principal).getId();
        if (groupId != null) {
            access.requireNotArchived(access.lockGroup(groupId));
            access.requireOwner(groupId, me);
            db.update("DELETE FROM people_requests WHERE group_id = ? AND created_at <= now() - interval '24 hours'", groupId);
        }
        int inserted = db.update("""
            INSERT INTO people_requests(id, sender_id, recipient_id, group_id)
            SELECT ?, ?, u.id, ? FROM users u WHERE u.email = ? AND u.status = 'ACTIVE' AND u.id <> ?
              AND NOT EXISTS (SELECT 1 FROM group_members m WHERE m.group_id = ? AND m.user_id = u.id AND m.status = 'ACTIVE')
            ON CONFLICT DO NOTHING
            """, UUID.randomUUID(), me, groupId, email.trim().toLowerCase(Locale.ROOT), me, groupId);
        if (inserted == 0) throw new ApiException(409, "REQUEST_UNAVAILABLE", "Check the address and existing requests");
    }

    public void accept(SessionPrincipal principal, UUID id) {
        var user = access.requireActiveUser(principal);
        var rows = db.queryForList("""
            SELECT sender_id, group_id FROM people_requests
            WHERE id = ? AND recipient_id = ? AND NOT accepted
              AND (group_id IS NULL OR created_at > now() - interval '24 hours') FOR UPDATE
            """, id, user.getId());
        if (rows.isEmpty()) throw missing();
        UUID groupId = (UUID) rows.getFirst().get("group_id");
        if (groupId == null) {
            db.update("UPDATE people_requests SET accepted = true WHERE id = ?", id);
        } else {
            var group = access.lockGroup(groupId);
            access.requireNotArchived(group);
            access.requireOwner(groupId, (UUID) rows.getFirst().get("sender_id"));
            groups.joinAccount(group, user, Instant.now());
            db.update("DELETE FROM people_requests WHERE id = ?", id);
        }
    }

    public void remove(SessionPrincipal principal, UUID id) {
        UUID me = access.requireActiveUser(principal).getId();
        if (db.update("DELETE FROM people_requests WHERE id = ? AND (sender_id = ? OR recipient_id = ?)", id, me, me) == 0)
            throw missing();
    }

    private ApiException missing() {
        return new ApiException(404, "REQUEST_NOT_FOUND", "Request unavailable");
    }
}
