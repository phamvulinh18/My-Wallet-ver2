package com.mywallet.modules.transactions;

import com.mywallet.common.ApiException;
import com.mywallet.common.ApiResponse;
import com.mywallet.modules.categories.CategoryEntity;
import com.mywallet.modules.categories.CategoryRepository;
import com.mywallet.modules.currencies.CurrencyEntity;
import com.mywallet.modules.currencies.CurrencyRepository;
import com.mywallet.modules.transactionimages.TransactionImageEntity;
import com.mywallet.modules.transactionimages.TransactionImageRepository;
import com.mywallet.modules.users.UserEntity;
import com.mywallet.modules.wallets.WalletEntity;
import com.mywallet.modules.wallets.WalletRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionRepository transactionRepository;
    private final TransactionImageRepository imageRepository;
    private final WalletRepository walletRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;

    public TransactionController(TransactionRepository transactionRepository,
                                 TransactionImageRepository imageRepository,
                                 WalletRepository walletRepository,
                                 CategoryRepository categoryRepository,
                                 CurrencyRepository currencyRepository) {
        this.transactionRepository = transactionRepository;
        this.imageRepository = imageRepository;
        this.walletRepository = walletRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
    }

    public static class TxDto {
        public String id; // clientUuid
        public String title;
        public String category;
        public String wallet;
        public String time;
        public String date;
        public long amount;
        public boolean hasReceiptPhoto;
        public double latitude;
        public double longitude;
        public String locationName;
        public String photoUri;
        public String note;
    }

    public static class BatchSyncRequest {
        public List<TxDto> transactions = new ArrayList<>();
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list(@AuthenticationPrincipal UserEntity user) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        List<TransactionEntity> rows = transactionRepository.findByUserIdOrderByTxDateDescTxTimeDescIdDesc(user.getId());
        Map<Long, String> photoMap = new HashMap<>();
        if (!rows.isEmpty()) {
            List<Long> ids = rows.stream().map(TransactionEntity::getId).toList();
            for (TransactionImageEntity img : imageRepository.findByTransactionIdIn(ids)) {
                photoMap.putIfAbsent(img.getTransaction().getId(), img.getImageUrl());
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (TransactionEntity tx : rows) {
            result.add(toDto(tx, photoMap.get(tx.getId())));
        }
        return ResponseEntity.ok(ApiResponse.ok("Danh sách giao dịch", result));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> upsert(
            @AuthenticationPrincipal UserEntity user,
            @RequestBody TxDto req) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        TransactionEntity saved = upsertOne(user, req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Đã lưu giao dịch vào database", toDto(saved, req.photoUri)));
    }

    @PostMapping("/batch-sync")
    @Transactional
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> batchSync(
            @AuthenticationPrincipal UserEntity user,
            @RequestBody BatchSyncRequest req) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        if (req != null && req.transactions != null) {
            for (TxDto dto : req.transactions) {
                upsertOne(user, dto);
            }
        }
        return list(user);
    }

    @DeleteMapping("/{clientUuid}")
    @Transactional
    public ResponseEntity<ApiResponse<Object>> delete(
            @AuthenticationPrincipal UserEntity user,
            @PathVariable String clientUuid) {
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        transactionRepository.findByClientUuidAndUserId(clientUuid, user.getId()).ifPresent(tx -> {
            WalletEntity wallet = tx.getWallet();
            wallet.setBalance(wallet.getBalance() - tx.getAmount());
            walletRepository.save(wallet);
            transactionRepository.delete(tx);
        });
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa giao dịch", null));
    }

    private TransactionEntity upsertOne(UserEntity user, TxDto req) {
        String uuid = (req.id != null && !req.id.isBlank()) ? req.id.trim() : UUID.randomUUID().toString();
        String scopedUuid = uuid.startsWith("u" + user.getId() + "_") ? uuid : ("u" + user.getId() + "_" + uuid);

        Optional<TransactionEntity> existing = transactionRepository.findByClientUuidAndUserId(scopedUuid, user.getId());
        if (existing.isPresent()) {
            return existing.get();
        }

        String walletName = (req.wallet != null && !req.wallet.isBlank()) ? req.wallet.trim() : "Wallet";
        WalletEntity wallet = resolveOrCreateWallet(user, walletName);

        String catName = (req.category != null && !req.category.isBlank()) ? req.category.trim() : "Khác";
        CategoryEntity category = categoryRepository.findFirstByNameIgnoreCase(catName).orElse(null);

        TransactionEntity entity = new TransactionEntity();
        entity.setClientUuid(scopedUuid);
        entity.setUser(user);
        entity.setWallet(wallet);
        entity.setCategory(category);
        entity.setTitle((req.title != null && !req.title.isBlank()) ? req.title.trim() : catName);
        entity.setCategoryName(catName);
        entity.setWalletName(wallet.getName());
        entity.setType(req.amount >= 0 ? "INCOME" : "EXPENSE");
        entity.setAmount(req.amount);
        entity.setTxDate((req.date != null && !req.date.isBlank()) ? req.date : "2026-11-23");
        entity.setTxTime((req.time != null && !req.time.isBlank()) ? req.time : "12:00");
        entity.setLatitude(req.latitude);
        entity.setLongitude(req.longitude);
        entity.setLocationName(req.locationName);
        entity.setHasReceiptPhoto(req.hasReceiptPhoto || (req.photoUri != null && !req.photoUri.isBlank()));
        entity.setNote(req.note);
        entity = transactionRepository.save(entity);

        wallet.setBalance(wallet.getBalance() + req.amount);
        walletRepository.save(wallet);

        if (req.photoUri != null && !req.photoUri.isBlank()) {
            TransactionImageEntity img = new TransactionImageEntity();
            img.setTransaction(entity);
            img.setImageUrl(req.photoUri);
            imageRepository.save(img);
        }

        return entity;
    }

    private WalletEntity resolveOrCreateWallet(UserEntity user, String name) {
        return walletRepository.findFirstByUserIdAndNameIgnoreCase(user.getId(), name)
                .orElseGet(() -> {
                    CurrencyEntity vnd = currencyRepository.findByCodeIgnoreCase("VND").orElseThrow();
                    WalletEntity w = new WalletEntity();
                    w.setUser(user);
                    w.setCurrency(vnd);
                    w.setName(name);
                    w.setWalletType("Bank".equalsIgnoreCase(name) ? "BANK" : "CASH");
                    w.setBalance(0L);
                    return walletRepository.save(w);
                });
    }

    private Map<String, Object> toDto(TransactionEntity tx, String photoUri) {
        String prefix = "u" + tx.getUser().getId() + "_";
        String cleanId = tx.getClientUuid().startsWith(prefix)
                ? tx.getClientUuid().substring(prefix.length())
                : tx.getClientUuid();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", cleanId);
        m.put("serverId", tx.getId());
        m.put("title", tx.getTitle());
        m.put("category", tx.getCategoryName());
        m.put("wallet", tx.getWalletName());
        m.put("time", tx.getTxTime());
        m.put("date", tx.getTxDate());
        m.put("amount", tx.getAmount());
        m.put("hasReceiptPhoto", tx.isHasReceiptPhoto());
        m.put("latitude", tx.getLatitude());
        m.put("longitude", tx.getLongitude());
        m.put("locationName", tx.getLocationName());
        m.put("photoUri", photoUri);
        m.put("note", tx.getNote());
        return m;
    }
}
