package com.finsync.security;

public final class ResourceAuthorization {
    private ResourceAuthorization() {
    }

    public static boolean canAccessUser(Long authenticatedUserId, Long resourceOwnerId) {
        if (authenticatedUserId == null || resourceOwnerId == null) {
            return false;
        }
        return authenticatedUserId.equals(resourceOwnerId);
    }

    public static boolean canAccessGroupMember(Long authenticatedUserId, Long groupMemberUserId) {
        if (authenticatedUserId == null || groupMemberUserId == null) {
            return false;
        }
        return authenticatedUserId.equals(groupMemberUserId);
    }
}
