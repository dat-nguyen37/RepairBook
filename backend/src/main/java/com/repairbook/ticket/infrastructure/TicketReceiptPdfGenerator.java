package com.repairbook.ticket.infrastructure;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.repairbook.ticket.domain.Ticket;
import com.repairbook.ticket.domain.TicketItem;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Component
public class TicketReceiptPdfGenerator {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color HEADER_BG = new Color(235, 241, 248);
    private static final Color TOTAL_BG = new Color(245, 247, 250);
    private static final List<String> CANDIDATE_FONTS = List.of(
            "C:/Windows/Fonts/arial.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"
    );

    public byte[] generate(
            Ticket ticket,
            String customerName,
            String customerPhone,
            List<String> technicianNames,
            List<TicketItem> items
    ) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(document, out);
            document.open();

            FontResolution fontRes = resolveUnicodeFont();
            BaseFont baseFont = fontRes.baseFont();
            String currencySuffix = fontRes.unicode() ? " ₫" : " d";

            Font titleFont = new Font(baseFont, 16, Font.BOLD);
            Font headingFont = new Font(baseFont, 10.5f, Font.BOLD);
            Font normalFont = new Font(baseFont, 10, Font.NORMAL);

            Paragraph title = new Paragraph("BIÊN NHẬN PHIẾU SỬA CHỮA", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(14);
            document.add(title);

            document.add(infoLine("Mã phiếu: ", ticket.getCode(), headingFont, headingFont));
            document.add(infoLine(
                    "Khách hàng: ",
                    safe(customerName) + (customerPhone != null && !customerPhone.isBlank() ? " - SĐT: " + customerPhone : ""),
                    headingFont,
                    normalFont
            ));
            document.add(infoLine("Địa chỉ sửa chữa: ", safe(ticket.getServiceAddress()), headingFont, normalFont));
            String deviceInfo = safe(ticket.getDeviceType())
                    + (ticket.getDeviceBrand() != null && !ticket.getDeviceBrand().isBlank() ? " / " + ticket.getDeviceBrand() : "")
                    + (ticket.getDeviceModel() != null && !ticket.getDeviceModel().isBlank() ? " " + ticket.getDeviceModel() : "");
            document.add(infoLine("Thiết bị: ", deviceInfo, headingFont, normalFont));
            document.add(infoLine("Mô tả lỗi: ", safe(ticket.getProblemDescription()), headingFont, normalFont));
            String techText = (technicianNames == null || technicianNames.isEmpty())
                    ? "Chưa phân công"
                    : String.join(", ", technicianNames);
            document.add(infoLine("Nhân viên thực hiện: ", techText, headingFont, normalFont));
            document.add(infoLine(
                    "Ngày tạo: ",
                    DATE_FMT.format(ticket.getCreatedAt().atZone(VN_ZONE)),
                    headingFont,
                    normalFont
            ));
            if (ticket.getWarrantyUntil() != null) {
                document.add(infoLine("Bảo hành đến: ", DATE_FMT.format(ticket.getWarrantyUntil()), headingFont, normalFont));
            }
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{0.8f, 4.6f, 1.0f, 1.8f, 2.0f});
            table.setWidthPercentage(100);
            addHeaderCell(table, "STT", headingFont, Element.ALIGN_CENTER);
            addHeaderCell(table, "Nội dung", headingFont, Element.ALIGN_LEFT);
            addHeaderCell(table, "SL", headingFont, Element.ALIGN_RIGHT);
            addHeaderCell(table, "Đơn giá", headingFont, Element.ALIGN_RIGHT);
            addHeaderCell(table, "Thành tiền", headingFont, Element.ALIGN_RIGHT);

            int index = 1;
            for (TicketItem item : items) {
                table.addCell(bodyCell(String.valueOf(index++), normalFont, Element.ALIGN_CENTER));
                table.addCell(bodyCell(safe(item.getName()), normalFont, Element.ALIGN_LEFT));
                table.addCell(bodyCell(item.getQuantity().stripTrailingZeros().toPlainString(), normalFont, Element.ALIGN_RIGHT));
                table.addCell(bodyCell(formatVnd(item.getUnitPrice(), currencySuffix), normalFont, Element.ALIGN_RIGHT));
                table.addCell(bodyCell(formatVnd(item.getAmount(), currencySuffix), normalFont, Element.ALIGN_RIGHT));
            }

            long subtotal = Math.addExact(ticket.getLaborTotal(), ticket.getPartsTotal());
            String vatLabel = "VAT (" + (ticket.getVatRate() != null
                    ? ticket.getVatRate().stripTrailingZeros().toPlainString()
                    : "0") + "%)";
            addSummaryRow(table, "Tạm tính", formatVnd(subtotal, currencySuffix), normalFont, normalFont, null);
            addSummaryRow(table, "Giảm giá", formatVnd(ticket.getDiscount(), currencySuffix), normalFont, normalFont, null);
            addSummaryRow(table, vatLabel, formatVnd(ticket.getVatAmount(), currencySuffix), normalFont, normalFont, null);
            addSummaryRow(table, "TỔNG TIỀN", formatVnd(ticket.getTotalAmount(), currencySuffix), headingFont, headingFont, TOTAL_BG);

            document.add(table);

            Paragraph spacer = new Paragraph(" ");
            spacer.setSpacingBefore(18);
            document.add(spacer);

            PdfPTable signTable = new PdfPTable(new float[]{1f, 1f});
            signTable.setWidthPercentage(100);
            signTable.addCell(signatureCell("Khách hàng", "(Ký, ghi rõ họ tên)", headingFont, normalFont));
            signTable.addCell(signatureCell("Nhân viên thực hiện", "(Ký, ghi rõ họ tên)", headingFont, normalFont));
            document.add(signTable);

            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tạo biên nhận PDF cho phiếu " + ticket.getCode(), ex);
        }
    }

    private Paragraph infoLine(String label, String value, Font labelFont, Font valueFont) {
        Paragraph p = new Paragraph();
        p.setSpacingAfter(2);
        p.add(new Phrase(label, labelFont));
        p.add(new Phrase(value, valueFont));
        return p;
    }

    private FontResolution resolveUnicodeFont() throws Exception {
        for (String fontPath : CANDIDATE_FONTS) {
            if (Files.exists(Path.of(fontPath))) {
                return new FontResolution(
                        BaseFont.createFont(fontPath, BaseFont.IDENTITY_H, BaseFont.EMBEDDED),
                        true
                );
            }
        }
        return new FontResolution(
                BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED),
                false
        );
    }

    private void addHeaderCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(HEADER_BG);
        cell.setHorizontalAlignment(align);
        cell.setPadding(6);
        table.addCell(cell);
    }

    private PdfPCell bodyCell(String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(5);
        return cell;
    }

    private void addSummaryRow(
            PdfPTable table,
            String label,
            String value,
            Font labelFont,
            Font valueFont,
            Color bg
    ) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setColspan(4);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setPadding(6);
        if (bg != null) labelCell.setBackgroundColor(bg);
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        valueCell.setPadding(6);
        if (bg != null) valueCell.setBackgroundColor(bg);
        table.addCell(valueCell);
    }

    private PdfPCell signatureCell(String title, String subtitle, Font titleFont, Font subFont) {
        Paragraph p = new Paragraph();
        p.setAlignment(Element.ALIGN_CENTER);
        p.add(new Phrase(title + "\n", titleFont));
        p.add(new Phrase(subtitle, subFont));
        PdfPCell cell = new PdfPCell(p);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        return cell;
    }

    private String formatVnd(long amount, String suffix) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        symbols.setGroupingSeparator('.');
        return new DecimalFormat("#,##0", symbols).format(amount) + suffix;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private record FontResolution(BaseFont baseFont, boolean unicode) {}
}
