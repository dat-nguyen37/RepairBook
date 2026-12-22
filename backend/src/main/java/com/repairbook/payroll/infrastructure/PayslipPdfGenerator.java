package com.repairbook.payroll.infrastructure;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.repairbook.payroll.application.PayslipDetailView;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.util.Locale;

@Component
public class PayslipPdfGenerator {

    private static final Locale VI_LOCALE = Locale.forLanguageTag("vi-VN");

    public byte[] generate(PayslipDetailView payslip) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            BaseFont baseFont = loadUnicodeFont();
            Font titleFont = new Font(baseFont, 16, Font.BOLD);
            Font boldFont = new Font(baseFont, 10, Font.BOLD);
            Font normalFont = new Font(baseFont, 10, Font.NORMAL);

            Paragraph title = new Paragraph(
                    "PHIẾU LƯƠNG THÁNG " + payslip.month() + "/" + payslip.year(),
                    titleFont
            );
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(12);
            doc.add(title);

            doc.add(new Paragraph("Nhân viên: " + payslip.employeeName() + " (" + payslip.employeeCode() + ")", boldFont));
            doc.add(new Paragraph("Kiểu lương: " + formatPayType(payslip.payType()) + " | Mức lương: " + formatMoney(payslip.rateAmount()), normalFont));
            doc.add(new Paragraph("Công chuẩn kỳ: " + payslip.standardWorkdays().stripTrailingZeros().toPlainString() + " ngày | Trạng thái: " + formatStatus(payslip.status()), normalFont));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[]{4.2f, 1.3f, 2.0f, 2.0f});
            table.setWidthPercentage(100);
            addHeader(table, "Diễn giải", boldFont);
            addHeader(table, "Số lượng", boldFont);
            addHeader(table, "Đơn giá", boldFont);
            addHeader(table, "Thành tiền", boldFont);

            for (var line : payslip.lines()) {
                PdfPCell descCell = new PdfPCell(new Phrase(line.description(), normalFont));
                descCell.setPadding(5);
                table.addCell(descCell);
                table.addCell(rightCell(line.quantity() != null ? line.quantity().stripTrailingZeros().toPlainString() : "", normalFont));
                table.addCell(rightCell(line.unitAmount() != null ? formatMoney(line.unitAmount()) : "", normalFont));
                table.addCell(rightCell(formatMoney(line.amount()), normalFont));
            }
            doc.add(table);

            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Tổng thu nhập: " + formatMoney(payslip.grossAmount()), normalFont));
            doc.add(new Paragraph("Tổng khấu trừ: " + formatMoney(payslip.deductionAmount()), normalFont));
            doc.add(new Paragraph("THỰC NHẬN: " + formatMoney(payslip.netAmount()), titleFont));

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tạo phiếu lương PDF", ex);
        }
    }

    private void addHeader(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new Color(235, 240, 248));
        cell.setPadding(6);
        table.addCell(cell);
    }

    private PdfPCell rightCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(5);
        return cell;
    }

    private BaseFont loadUnicodeFont() throws Exception {
        String[] candidates = {
                "C:/Windows/Fonts/arial.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
        };
        for (String path : candidates) {
            try {
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            } catch (Exception ignored) {
            }
        }
        return BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
    }

    private String formatMoney(long amount) {
        return NumberFormat.getNumberInstance(VI_LOCALE).format(amount) + " đ";
    }

    private String formatPayType(com.repairbook.employee.domain.PayType payType) {
        if (payType == null) return "";
        return switch (payType) {
            case MONTHLY -> "Theo tháng";
            case DAILY -> "Theo ngày";
            case HOURLY -> "Theo giờ";
        };
    }

    private String formatStatus(String status) {
        if (status == null) return "";
        return switch (status) {
            case "PREVIEW" -> "Tạm tính";
            case "LOCKED" -> "Đã chốt";
            case "PAID" -> "Đã trả lương";
            default -> status;
        };
    }
}
