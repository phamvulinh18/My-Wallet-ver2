package com.mywallet.repositories;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;

import com.mywallet.R;
import com.mywallet.models.TransactionModel;
import com.mywallet.network.ApiClient;
import com.mywallet.network.ApiModels;
import com.mywallet.network.AuthSessionManager;
import com.mywallet.utils.LocationHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Response;

/**
 * Kho dữ liệu giao dịch thực tế (100% SQLite cục bộ + đồng bộ MySQL Backend, không dữ liệu mẫu).
 */
public class TransactionRepository {

    public interface SyncCallback {
        void onSyncFinished(boolean fromServer);
    }

    private static TransactionRepository instance;
    private final Context appContext;
    private final WalletDatabaseHelper dbHelper;
    private final AuthSessionManager sessionManager;
    private final List<TransactionModel> allTransactions = new ArrayList<>();
    private final ExecutorService syncExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private long loadedUserId = -1L;

    private final WalletDatabaseHelper.TransactionStyleResolver styleResolver = new WalletDatabaseHelper.TransactionStyleResolver() {
        @Override
        public int resolveIcon(String category) {
            return resolveCategoryIcon(category);
        }

        @Override
        public int resolveColor(String category) {
            return resolveCategoryColor(category);
        }
    };

    private TransactionRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.dbHelper = WalletDatabaseHelper.getInstance(appContext);
        this.sessionManager = AuthSessionManager.getInstance(appContext);
        reloadForCurrentUser();
    }

    public static synchronized TransactionRepository getInstance(Context context) {
        if (instance == null) {
            instance = new TransactionRepository(context);
        }
        return instance;
    }

    public synchronized void reloadForCurrentUser() {
        long uid = Math.max(0L, sessionManager.getUserId());
        loadedUserId = uid;
        allTransactions.clear();
        allTransactions.addAll(dbHelper.getTransactionsForUser(uid, styleResolver));
    }

    public void syncWithServerAsync(SyncCallback callback) {
        if (!sessionManager.isLoggedIn()) {
            if (callback != null) mainHandler.post(() -> callback.onSyncFinished(false));
            return;
        }
        final long uid = sessionManager.getUserId();
        syncExecutor.execute(() -> {
            boolean synced = false;
            try {
                List<TransactionModel> pending = dbHelper.getPendingSyncTransactions(uid, styleResolver);
                if (!pending.isEmpty()) {
                    List<ApiModels.TxSyncDto> dtos = new ArrayList<>();
                    for (TransactionModel tx : pending) {
                        dtos.add(toSyncDto(tx));
                    }
                    Response<ApiModels.ApiResponse<List<ApiModels.TxSyncDto>>> pushResp = ApiClient
                            .getService(appContext)
                            .batchSyncTransactions(new ApiModels.BatchSyncRequest(dtos))
                            .execute();
                    if (pushResp.isSuccessful() && pushResp.body() != null && pushResp.body().data != null) {
                        for (TransactionModel tx : pending) {
                            dbHelper.markSynced(uid, tx.getId());
                        }
                        applyServerRows(uid, pushResp.body().data);
                        synced = true;
                    }
                } else {
                    Response<ApiModels.ApiResponse<List<ApiModels.TxSyncDto>>> pullResp = ApiClient
                            .getService(appContext)
                            .getTransactions()
                            .execute();
                    if (pullResp.isSuccessful() && pullResp.body() != null && pullResp.body().data != null) {
                        applyServerRows(uid, pullResp.body().data);
                        synced = true;
                    }
                }
            } catch (Exception ignored) {
            }

            final boolean ok = synced;
            mainHandler.post(() -> {
                reloadForCurrentUser();
                if (callback != null) {
                    callback.onSyncFinished(ok);
                }
            });
        });
    }

    private void applyServerRows(long uid, List<ApiModels.TxSyncDto> serverRows) {
        List<TransactionModel> mapped = new ArrayList<>();
        for (ApiModels.TxSyncDto dto : serverRows) {
            double lat = dto.latitude;
            double lng = dto.longitude;
            String loc = dto.locationName;
            if (Math.abs(lat) < 0.0001 && dto.amount < 0) {
                lat = LocationHelper.DEFAULT_LAT;
                lng = LocationHelper.DEFAULT_LNG;
                loc = LocationHelper.DEFAULT_AREA_NAME;
            }
            mapped.add(new TransactionModel(
                    dto.id,
                    dto.title,
                    dto.category,
                    dto.wallet,
                    dto.time,
                    dto.date,
                    dto.amount,
                    resolveCategoryIcon(dto.category),
                    resolveCategoryColor(dto.category),
                    dto.hasReceiptPhoto,
                    lat,
                    lng,
                    loc,
                    dto.photoUri
            ));
        }
        dbHelper.replaceAllSyncedForUser(uid, mapped);
    }

    private ApiModels.TxSyncDto toSyncDto(TransactionModel tx) {
        ApiModels.TxSyncDto dto = new ApiModels.TxSyncDto();
        dto.id = tx.getId();
        dto.title = tx.getTitle();
        dto.category = tx.getCategory();
        dto.wallet = tx.getWallet();
        dto.time = tx.getTime();
        dto.date = tx.getDate();
        dto.amount = tx.getAmount();
        dto.hasReceiptPhoto = tx.isHasReceiptPhoto();
        dto.latitude = tx.getLatitude();
        dto.longitude = tx.getLongitude();
        dto.locationName = tx.getLocationName();
        dto.photoUri = tx.getPhotoUri();
        return dto;
    }

    private int resolveCategoryIcon(String category) {
        if ("Mua sắm".equalsIgnoreCase(category)) return R.drawable.ic_shopping_bag;
        if ("Ăn uống".equalsIgnoreCase(category)) return R.drawable.ic_restaurant;
        if ("Cà phê".equalsIgnoreCase(category)) return R.drawable.ic_cat_coffee;
        if ("Di chuyển".equalsIgnoreCase(category)) return R.drawable.ic_cat_bus;
        if ("Lương".equalsIgnoreCase(category)) return R.drawable.ic_cat_salary;
        return R.drawable.ic_cat_more;
    }

    private int resolveCategoryColor(String category) {
        if ("Mua sắm".equalsIgnoreCase(category)) return Color.parseColor("#EC4899");
        if ("Ăn uống".equalsIgnoreCase(category)) return Color.parseColor("#22C55E");
        if ("Cà phê".equalsIgnoreCase(category)) return Color.parseColor("#D97706");
        if ("Di chuyển".equalsIgnoreCase(category)) return Color.parseColor("#0284C7");
        if ("Lương".equalsIgnoreCase(category)) return Color.parseColor("#10B981");
        if ("Hóa đơn".equalsIgnoreCase(category)) return Color.parseColor("#8B5CF6");
        return Color.parseColor("#64748B");
    }

    public synchronized List<TransactionModel> getAllTransactions() {
        long uid = Math.max(0L, sessionManager.getUserId());
        if (uid != loadedUserId) {
            reloadForCurrentUser();
        }
        return new ArrayList<>(allTransactions);
    }

    public List<TransactionModel> getTransactionsByDate(String dateStr) {
        List<TransactionModel> list = new ArrayList<>();
        for (TransactionModel tx : getAllTransactions()) {
            if (dateStr.equals(tx.getDate())) {
                list.add(tx);
            }
        }
        return list;
    }

    public List<TransactionModel> filterTransactions(String startDate, String endDate, String walletFilter) {
        List<TransactionModel> result = new ArrayList<>();
        for (TransactionModel tx : getAllTransactions()) {
            String d = tx.getDate();
            if (d == null) continue;
            if (d.compareTo(startDate) >= 0 && d.compareTo(endDate) <= 0) {
                if (walletFilter == null || "ALL".equalsIgnoreCase(walletFilter)
                        || "Tất cả".equalsIgnoreCase(walletFilter)
                        || walletFilter.equalsIgnoreCase(tx.getWallet())) {
                    result.add(tx);
                }
            }
        }
        return result;
    }

    public synchronized void addTransaction(TransactionModel tx) {
        if (tx == null) return;
        allTransactions.add(0, tx);
        long uid = Math.max(0L, sessionManager.getUserId());
        dbHelper.upsertTransaction(uid, tx, false);
        pushSingleAsync(uid, tx);
    }

    public synchronized void addTransactions(List<TransactionModel> items) {
        if (items == null || items.isEmpty()) return;
        long uid = Math.max(0L, sessionManager.getUserId());
        for (int i = items.size() - 1; i >= 0; i--) {
            TransactionModel tx = items.get(i);
            allTransactions.add(0, tx);
            dbHelper.upsertTransaction(uid, tx, false);
        }
        syncWithServerAsync(null);
    }

    private void pushSingleAsync(long uid, TransactionModel tx) {
        if (uid <= 0 || !sessionManager.isLoggedIn()) return;
        syncExecutor.execute(() -> {
            try {
                Response<ApiModels.ApiResponse<ApiModels.TxSyncDto>> resp = ApiClient
                        .getService(appContext)
                        .upsertTransaction(toSyncDto(tx))
                        .execute();
                if (resp.isSuccessful()) {
                    dbHelper.markSynced(uid, tx.getId());
                }
            } catch (Exception ignored) {
            }
        });
    }
}
