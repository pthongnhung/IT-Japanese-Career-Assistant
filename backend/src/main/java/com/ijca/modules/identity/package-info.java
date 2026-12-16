/**
 * Miền nghiệp vụ: Identity (Tài khoản, phiên đăng nhập, phân quyền, quyền dữ liệu).
 * Quy ước phân lớp bên trong module (theo SRS Chương 15):
 * - api: Controller, Request/Response DTO, Validation
 * - application: Use case service (@Transactional)
 * - domain: Entity, quy tắc nghiệp vụ thuần
 * - infrastructure: Repository (JPA), adapter kỹ thuật
 *
 * Lưu ý T001: Chỉ dựng ranh giới module, chưa triển khai đăng nhập hay JWT (thuộc T027-T033).
 */
package com.ijca.modules.identity;
