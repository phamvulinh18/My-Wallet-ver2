package com.mywallet.modules.system;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "NhatKyNguoiDung")
public class UserActivityEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 80)
    private String username;

    @Column(name = "action_type", nullable = false, length = 40)
    private String actionType; // REGISTER | LOGIN | LOGOUT | ADD_TX | DEL_TX | WALLET | TRANSFER | BUDGET | CATEGORY | PROFILE | PASSWORD | FEEDBACK

    @Column(name = "action_label", nullable = false, length = 160)
    private String actionLabel;

    @Column(length = 255)
    private String detail;

    @Column(name = "packet_type", nullable = false, length = 20)
    private String packetType = "STRING";

    @Column(name = "client_addr", length = 80)
    private String clientAddr;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String actionLabel) { this.actionLabel = actionLabel; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public String getPacketType() { return packetType; }
    public void setPacketType(String packetType) { this.packetType = packetType; }
    public String getClientAddr() { return clientAddr; }
    public void setClientAddr(String clientAddr) { this.clientAddr = clientAddr; }
    public Instant getCreatedAt() { return createdAt; }
}
