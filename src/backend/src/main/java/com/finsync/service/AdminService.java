package com.finsync.service;

import com.finsync.dto.AdminDtos.AdminAuditLogPageResponse;
import com.finsync.dto.AdminDtos.AdminCategoryResponse;
import com.finsync.dto.AdminDtos.AdminTelemetryResponse;
import com.finsync.dto.AdminDtos.AdminUserPageResponse;
import com.finsync.dto.AdminDtos.AdminUserResponse;
import com.finsync.dto.AdminDtos.CreateAdminCategoryRequest;
import com.finsync.dto.AdminDtos.LockUserRequest;
import com.finsync.dto.AdminDtos.UnlockUserRequest;
import com.finsync.dto.AdminDtos.UpdateAdminCategoryRequest;
import com.finsync.entity.enums.AdminAuditAction;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.security.SessionPrincipal;

import java.util.List;
import java.util.UUID;

public interface AdminService {

    AdminUserPageResponse listUsers(SessionPrincipal principal,
                                    UserStatus status,
                                    UserRole role,
                                    String query,
                                    int page,
                                    int size);

    AdminUserResponse lockUser(SessionPrincipal principal, UUID targetUserId, LockUserRequest request);

    AdminUserResponse unlockUser(SessionPrincipal principal, UUID targetUserId, UnlockUserRequest request);

    List<AdminCategoryResponse> listCategories(SessionPrincipal principal, CategoryType type, boolean includeArchived);

    AdminCategoryResponse createCategory(SessionPrincipal principal, CreateAdminCategoryRequest request);

    AdminCategoryResponse updateCategory(SessionPrincipal principal, UUID categoryId, UpdateAdminCategoryRequest request);

    AdminCategoryResponse archiveCategory(SessionPrincipal principal, UUID categoryId);

    AdminCategoryResponse restoreCategory(SessionPrincipal principal, UUID categoryId);

    AdminTelemetryResponse getTelemetry(SessionPrincipal principal);

    AdminAuditLogPageResponse listAuditLogs(SessionPrincipal principal,
                                            AdminAuditAction action,
                                            UUID adminUserId,
                                            UUID targetUserId,
                                            UUID categoryId,
                                            int page,
                                            int size);
}
