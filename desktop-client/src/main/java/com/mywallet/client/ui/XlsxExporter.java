package com.mywallet.client.ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Pure Java OOXML (.xlsx) workbook writer using java.util.zip (zero third-party POI bloat).
 * Generates styled 2-sheet Excel workbooks compatible with Microsoft Excel, LibreOffice, and Google Sheets.
 */
public final class XlsxExporter {

    private XlsxExporter() {}

    // Style indices mapped in xl/styles.xml:
    // 0: default text, 1: bold blue header (white text), 2: currency integer (#,##0),
    // 3: income currency (#,##0 green), 4: expense currency (#,##0 red), 5: bold section title
    private static final int ST_TEXT = 0;
    private static final int ST_HEADER = 1;
    private static final int ST_MONEY = 2;
    private static final int ST_INCOME = 3;
    private static final int ST_EXPENSE = 4;
    private static final int ST_TITLE = 5;

    public static void exportStatement(File outFile,
                                       String username,
                                       List<Map<String, Object>> transactions,
                                       List<Map<String, Object>> wallets,
                                       List<Map<String, Object>> budgets) throws IOException {
        String sheet1 = buildTransactionsSheet(username, transactions);
        String sheet2 = buildAccountsAndBudgetsSheet(wallets, budgets);

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outFile))) {
            putEntry(zos, "[Content_Types].xml", contentTypesXml());
            putEntry(zos, "_rels/.rels", rootRelsXml());
            putEntry(zos, "xl/workbook.xml", workbookXml());
            putEntry(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml());
            putEntry(zos, "xl/styles.xml", stylesXml());
            putEntry(zos, "xl/worksheets/sheet1.xml", sheet1);
            putEntry(zos, "xl/worksheets/sheet2.xml", sheet2);
        }
    }

    private static String buildTransactionsSheet(String username, List<Map<String, Object>> txs) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sb.append("<cols>")
          .append(colDef(1, 10)).append(colDef(2, 13)).append(colDef(3, 8))
          .append(colDef(4, 12)).append(colDef(5, 18)).append(colDef(6, 16))
          .append(colDef(7, 26)).append(colDef(8, 18)).append(colDef(9, 28))
          .append("</cols><sheetData>");

        int r = 1;
        sb.append(rowXml(r++,
                strCell(1, r - 1, "SAO KÊ GIAO DỊCH CÁ NHÂN - @" + safe(username), ST_TITLE)));
        r++; // blank spacer row 2

        sb.append(rowXml(r++,
                strCell(1, r - 1, "ID", ST_HEADER),
                strCell(2, r - 1, "Ngày", ST_HEADER),
                strCell(3, r - 1, "Giờ", ST_HEADER),
                strCell(4, r - 1, "Loại", ST_HEADER),
                strCell(5, r - 1, "Danh mục", ST_HEADER),
                strCell(6, r - 1, "Ví / Nguồn", ST_HEADER),
                strCell(7, r - 1, "Tiêu đề", ST_HEADER),
                strCell(8, r - 1, "Số tiền (VNĐ)", ST_HEADER),
                strCell(9, r - 1, "Ghi chú", ST_HEADER)));

        long totalIncome = 0L;
        long totalExpense = 0L;
        for (Map<String, Object> tx : txs) {
            long id = Theme.num(tx.get("serverId"));
            long amt = Theme.num(tx.get("amount"));
            String tp = Theme.str(tx.get("type"));
            if (!"TRANSFER".equalsIgnoreCase(tp)) {
                if (amt > 0) totalIncome += amt;
                else if (amt < 0) totalExpense += Math.abs(amt);
            }
            String tpVi = "INCOME".equalsIgnoreCase(tp) ? "Thu nhập"
                    : ("TRANSFER".equalsIgnoreCase(tp) ? "Chuyển ví" : "Chi tiêu");
            int amtStyle = "TRANSFER".equalsIgnoreCase(tp) ? ST_MONEY : (amt >= 0 ? ST_INCOME : ST_EXPENSE);

            int curRow = r++;
            sb.append(rowXml(curRow,
                    numCell(1, curRow, id, ST_TEXT),
                    strCell(2, curRow, Theme.str(tx.get("date")), ST_TEXT),
                    strCell(3, curRow, Theme.str(tx.get("time")), ST_TEXT),
                    strCell(4, curRow, tpVi, ST_TEXT),
                    strCell(5, curRow, Theme.str(tx.get("category")), ST_TEXT),
                    strCell(6, curRow, Theme.str(tx.get("wallet")), ST_TEXT),
                    strCell(7, curRow, Theme.str(tx.get("title")), ST_TEXT),
                    numCell(8, curRow, amt, amtStyle),
                    strCell(9, curRow, Theme.str(tx.get("note")), ST_TEXT)));
        }

        r++; // spacer
        int rInc = r++;
        sb.append(rowXml(rInc,
                strCell(7, rInc, "Tổng Thu nhập:", ST_TITLE),
                numCell(8, rInc, totalIncome, ST_INCOME)));
        int rExp = r++;
        sb.append(rowXml(rExp,
                strCell(7, rExp, "Tổng Chi tiêu:", ST_TITLE),
                numCell(8, rExp, totalExpense, ST_EXPENSE)));
        int rNet = r++;
        sb.append(rowXml(rNet,
                strCell(7, rNet, "Chênh lệch ròng:", ST_TITLE),
                numCell(8, rNet, totalIncome - totalExpense, totalIncome >= totalExpense ? ST_INCOME : ST_EXPENSE)));

        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String buildAccountsAndBudgetsSheet(List<Map<String, Object>> wallets,
                                                       List<Map<String, Object>> budgets) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sb.append("<cols>")
          .append(colDef(1, 22)).append(colDef(2, 16)).append(colDef(3, 18))
          .append(colDef(4, 18)).append(colDef(5, 18)).append(colDef(6, 18))
          .append("</cols><sheetData>");

        int r = 1;
        sb.append(rowXml(r, strCell(1, r, "TÀI KHOẢN & NGUỒN TIỀN", ST_TITLE)));
        r++;
        sb.append(rowXml(r,
                strCell(1, r, "Tên tài khoản", ST_HEADER),
                strCell(2, r, "Loại", ST_HEADER),
                strCell(3, r, "Số dư (VNĐ)", ST_HEADER)));
        r++;

        long sumBal = 0L;
        for (Map<String, Object> w : wallets) {
            long bal = Theme.num(w.get("balance"));
            sumBal += bal;
            sb.append(rowXml(r,
                    strCell(1, r, Theme.str(w.get("name")), ST_TEXT),
                    strCell(2, r, Theme.str(w.get("walletType")), ST_TEXT),
                    numCell(3, r, bal, bal >= 0 ? ST_INCOME : ST_EXPENSE)));
            r++;
        }
        sb.append(rowXml(r,
                strCell(1, r, "Tổng số dư tất cả ví:", ST_TITLE),
                numCell(3, r, sumBal, sumBal >= 0 ? ST_INCOME : ST_EXPENSE)));
        r += 2;

        sb.append(rowXml(r, strCell(1, r, "NGÂN SÁCH & LŨY KẾ THÁNG HIỆN TẠI", ST_TITLE)));
        r++;
        sb.append(rowXml(r,
                strCell(1, r, "Danh mục", ST_HEADER),
                strCell(2, r, "Lũy kế", ST_HEADER),
                strCell(3, r, "Hạn mức gốc", ST_HEADER),
                strCell(4, r, "Dư/Lố kỳ trước", ST_HEADER),
                strCell(5, r, "Hạn mức thực tế", ST_HEADER),
                strCell(6, r, "Đã chi tháng", ST_HEADER)));
        r++;

        for (Map<String, Object> b : budgets) {
            long eff = Theme.num(b.get("limitAmount"));
            long rawBase = Theme.num(b.get("baseLimit"));
            long base = rawBase > 0 ? rawBase : eff;
            long carry = Theme.num(b.get("carryOverAmount"));
            long spent = Theme.num(b.get("spentAmount"));
            boolean roll = Boolean.TRUE.equals(b.get("rolloverEnabled"));
            sb.append(rowXml(r,
                    strCell(1, r, Theme.str(b.get("categoryName")), ST_TEXT),
                    strCell(2, r, roll ? "Bật" : "Tắt", ST_TEXT),
                    numCell(3, r, base, ST_MONEY),
                    numCell(4, r, carry, carry >= 0 ? ST_INCOME : ST_EXPENSE),
                    numCell(5, r, eff, ST_MONEY),
                    numCell(6, r, spent, spent > eff ? ST_EXPENSE : ST_MONEY)));
            r++;
        }

        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static String colDef(int idx, int width) {
        return "<col min=\"" + idx + "\" max=\"" + idx + "\" width=\"" + width + "\" customWidth=\"1\"/>";
    }

    private static String rowXml(int rowNum, String... cells) {
        StringBuilder sb = new StringBuilder();
        sb.append("<row r=\"").append(rowNum).append("\">");
        for (String c : cells) sb.append(c);
        sb.append("</row>");
        return sb.toString();
    }

    private static String cellRef(int colIdx1, int rowNum) {
        StringBuilder col = new StringBuilder();
        int n = colIdx1;
        while (n > 0) {
            int rem = (n - 1) % 26;
            col.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return col.append(rowNum).toString();
    }

    private static String strCell(int col, int row, String val, int style) {
        return "<c r=\"" + cellRef(col, row) + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">"
                + escXml(val) + "</t></is></c>";
    }

    private static String numCell(int col, int row, long val, int style) {
        return "<c r=\"" + cellRef(col, row) + "\" s=\"" + style + "\" t=\"n\"><v>" + val + "</v></c>";
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static String escXml(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < 0x20 && ch != '\t' && ch != '\n' && ch != '\r') continue;
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&apos;");
                default -> out.append(ch);
            }
        }
        return out.toString();
    }

    private static void putEntry(ZipOutputStream zos, String name, String content) throws IOException {
        ZipEntry e = new ZipEntry(name);
        zos.putNextEntry(e);
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String contentTypesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
                + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                + "<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                + "</Types>";
    }

    private static String rootRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private static String workbookXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets>"
                + "<sheet name=\"Sao ke giao dich\" sheetId=\"1\" r:id=\"rId1\"/>"
                + "<sheet name=\"Tai khoan &amp; Ngan sach\" sheetId=\"2\" r:id=\"rId2\"/>"
                + "</sheets>"
                + "</workbook>";
    }

    private static String workbookRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/>"
                + "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                + "</Relationships>";
    }

    private static String stylesXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0\"/></numFmts>"
                + "<fonts count=\"5\">"
                + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FF16A34A\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><color rgb=\"FFDC2626\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"12\"/><color rgb=\"FF1C1C1E\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"3\">"
                + "<fill><patternFill patternType=\"none\"/></fill>"
                + "<fill><patternFill patternType=\"gray125\"/></fill>"
                + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF007AFF\"/></patternFill></fill>"
                + "</fills>"
                + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"6\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
                + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>"
                + "<xf numFmtId=\"164\" fontId=\"2\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"164\" fontId=\"3\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\"/>"
                + "<xf numFmtId=\"0\" fontId=\"4\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "</cellXfs>"
                + "</styleSheet>";
    }
}
