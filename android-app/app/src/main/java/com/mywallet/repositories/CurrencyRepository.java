package com.mywallet.repositories;

import com.mywallet.R;
import com.mywallet.models.CurrencyModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Kho dữ liệu tiền tệ toàn cầu chuẩn ISO 4217 với đầy đủ cờ các quốc gia.
 */
public class CurrencyRepository {

    public static List<CurrencyModel> getAllCurrencies() {
        List<CurrencyModel> list = new ArrayList<>();

        // Châu Á & Đông Nam Á
        list.add(new CurrencyModel("Việt Nam", "Việt Nam Đồng", "VND", "₫", R.drawable.flag_vn));
        list.add(new CurrencyModel("Nhật Bản", "Japanese Yen", "JPY", "¥", R.drawable.flag_jp));
        list.add(new CurrencyModel("Hàn Quốc", "Korean Won", "KRW", "₩", R.drawable.flag_kr));
        list.add(new CurrencyModel("Trung Quốc", "Chinese Yuan", "CNY", "¥", R.drawable.flag_cn));
        list.add(new CurrencyModel("Singapore", "Singapore Dollar", "SGD", "S$", R.drawable.flag_sg));
        list.add(new CurrencyModel("Thái Lan", "Thai Baht", "THB", "฿", R.drawable.flag_th));
        list.add(new CurrencyModel("Malaysia", "Malaysian Ringgit", "MYR", "RM", R.drawable.flag_my));
        list.add(new CurrencyModel("Indonesia", "Indonesian Rupiah", "IDR", "Rp", R.drawable.flag_id));
        list.add(new CurrencyModel("Philippines", "Philippine Peso", "PHP", "₱", R.drawable.flag_ph));
        list.add(new CurrencyModel("Ấn Độ", "Indian Rupee", "INR", "₹", R.drawable.flag_in));
        list.add(new CurrencyModel("Đài Loan", "New Taiwan Dollar", "TWD", "NT$", R.drawable.flag_cn));
        list.add(new CurrencyModel("Hồng Kông", "Hong Kong Dollar", "HKD", "HK$", R.drawable.flag_cn));

        // Châu Mỹ
        list.add(new CurrencyModel("Hoa Kỳ", "US Dollar", "USD", "$", R.drawable.flag_us));
        list.add(new CurrencyModel("Canada", "Canadian Dollar", "CAD", "CA$", R.drawable.flag_ca));
        list.add(new CurrencyModel("Brazil", "Brazilian Real", "BRL", "R$", R.drawable.flag_br));
        list.add(new CurrencyModel("Mexico", "Mexican Peso", "MXN", "Mex$", R.drawable.flag_mx));
        list.add(new CurrencyModel("Argentina", "Argentine Peso", "ARS", "$", R.drawable.flag_ar));

        // Châu Âu
        list.add(new CurrencyModel("Châu Âu (Eurozone)", "Euro", "EUR", "€", R.drawable.flag_eu));
        list.add(new CurrencyModel("Vương quốc Anh", "British Pound", "GBP", "£", R.drawable.flag_gb));
        list.add(new CurrencyModel("Thụy Sĩ", "Swiss Franc", "CHF", "CHF", R.drawable.flag_ch));
        list.add(new CurrencyModel("Nga", "Russian Ruble", "RUB", "₽", R.drawable.flag_ru));
        list.add(new CurrencyModel("Thụy Điển", "Swedish Krona", "SEK", "kr", R.drawable.flag_se));
        list.add(new CurrencyModel("Na Uy", "Norwegian Krone", "NOK", "kr", R.drawable.flag_no));
        list.add(new CurrencyModel("Đan Mạch", "Danish Krone", "DKK", "kr", R.drawable.flag_dk));
        list.add(new CurrencyModel("Ba Lan", "Polish Zloty", "PLN", "zł", R.drawable.flag_pl));
        list.add(new CurrencyModel("Thổ Nhĩ Kỳ", "Turkish Lira", "TRY", "₺", R.drawable.flag_tr));

        // Châu Đại Dương
        list.add(new CurrencyModel("Úc", "Australian Dollar", "AUD", "A$", R.drawable.flag_au));
        list.add(new CurrencyModel("New Zealand", "New Zealand Dollar", "NZD", "NZ$", R.drawable.flag_nz));

        // Trung Đông & Châu Phi
        list.add(new CurrencyModel("UAE (Các TVQ Ả Rập)", "UAE Dirham", "AED", "د.إ", R.drawable.flag_ae));
        list.add(new CurrencyModel("Ả Rập Xê Út", "Saudi Riyal", "SAR", "﷼", R.drawable.flag_sa));
        list.add(new CurrencyModel("Qatar", "Qatari Riyal", "QAR", "ر.ق", R.drawable.flag_qa));
        list.add(new CurrencyModel("Israel", "Israeli New Shekel", "ILS", "₪", R.drawable.flag_il));
        list.add(new CurrencyModel("Nam Phi", "South African Rand", "ZAR", "R", R.drawable.flag_za));
        list.add(new CurrencyModel("Ai Cập", "Egyptian Pound", "EGP", "E£", R.drawable.flag_eg));

        return list;
    }
}
