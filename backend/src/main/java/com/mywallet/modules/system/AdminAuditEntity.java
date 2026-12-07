package com.mywallet.modules.system;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "NhatKyQuanTri")
public class AdminAuditEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_username", nullable = false, length = 80)
    private String adminUsername;

    @Column(name = "action_type", nullable = false, length = 40)
    private String actionType; // LOGIN | LOCK_USER | UNLOCK_USER | DISABLE_USER | ROLE_CHANGE | DELETE_USER | CATEGORY | CURRENCY | FEEDBACK | NOTIFY | SETTING

    @Column(name = "target_label", length = 160)
    private String targetLabel;

    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(name = "client_addr", length = 80)
    private String clientAddr;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public String getAdminUsername() { return adminUsername; }
    public void setAdminUsername(String adminUsername) { this.adminUsername = adminUsername; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getTargetLabel() { return targetLabel; }
    public void setTargetLabel(String targetLabel) { this.targetLabel = targetLabel; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public String getClientAddr() { return clientAddr; }
    public void setClientAddr(String clientAddr) { this.clientAddr = clientAddr; }
    public Instant getCreatedAt() { return createdAt; }
}
