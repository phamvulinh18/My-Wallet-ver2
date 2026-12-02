package com.mywallet.modules.transactions;

import com.mywallet.modules.categories.CategoryEntity;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.wallets.WalletEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "GiaoDich")
public class TransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "client_uuid", nullable = false, unique = true, length = 64)
    private String clientUuid;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private WalletEntity wallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_wallet_id")
    private WalletEntity targetWallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private CategoryEntity category;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "category_name", nullable = false, length = 80)
    private String categoryName;

    @Column(name = "wallet_name", nullable = false, length = 60)
    private String walletName;

    @Column(nullable = false, length = 20)
    private String type = "EXPENSE";

    @Column(nullable = false)
    private long amount;

    @Column(name = "tx_date", nullable = false, length = 20)
    private String txDate;

    @Column(name = "tx_time", nullable = false, length = 10)
    private String txTime;

    @Column(nullable = false)
    private double latitude = 0;

    @Column(nullable = false)
    private double longitude = 0;

    @Column(name = "location_name", length = 180)
    private String locationName;

    @Column(name = "has_receipt_photo", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean hasReceiptPhoto = false;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public String getClientUuid() { return clientUuid; }
    public void setClientUuid(String clientUuid) { this.clientUuid = clientUuid; }
    public UserEntity getUser() { return user; }
    public void setUser(UserEntity user) { this.user = user; }
    public WalletEntity getWallet() { return wallet; }
    public void setWallet(WalletEntity wallet) { this.wallet = wallet; }
    public WalletEntity getTargetWallet() { return targetWallet; }
    public void setTargetWallet(WalletEntity targetWallet) { this.targetWallet = targetWallet; }
    public CategoryEntity getCategory() { return category; }
    public void setCategory(CategoryEntity category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getWalletName() { return walletName; }
    public void setWalletName(String walletName) { this.walletName = walletName; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public long getAmount() { return amount; }
    public void setAmount(long amount) { this.amount = amount; }
    public String getTxDate() { return txDate; }
    public void setTxDate(String txDate) { this.txDate = txDate; }
    public String getTxTime() { return txTime; }
    public void setTxTime(String txTime) { this.txTime = txTime; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }
    public boolean isHasReceiptPhoto() { return hasReceiptPhoto; }
    public void setHasReceiptPhoto(boolean hasReceiptPhoto) { this.hasReceiptPhoto = hasReceiptPhoto; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getCreatedAt() { return createdAt; }
}
