package com.bbt.ecom.Invoxa;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

@Service
class InvoicePdfService {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",
			Locale.ENGLISH);

	private final AppProperties properties;
	private final ResourceLoader resourceLoader;

	InvoicePdfService(AppProperties properties, ResourceLoader resourceLoader) {
		this.properties = properties;
		this.resourceLoader = resourceLoader;
	}

	byte[] generate(Invoice invoice) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Document document = new Document();
		try {
			PdfWriter.getInstance(document, out);
			document.open();

			String logoPath = properties.logoPath() == null ? "" : properties.logoPath().trim();
			if (!logoPath.isBlank()) {
				Resource resource = resourceLoader.getResource(logoPath);
				if (resource.exists()) {
					String path = resource.getFilename() == null ? "" : resource.getFilename().toLowerCase(Locale.ROOT);
					if (path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg")) {
						try (InputStream stream = resource.getInputStream()) {
							Image logo = Image.getInstance(stream.readAllBytes());
							logo.scaleToFit(80, 80);
							logo.setAlignment(Element.ALIGN_LEFT);
							document.add(logo);
						} catch (Exception ignored) {
							// A broken logo must never block invoice generation.
						}
					}
				}
			}

			Font titleFont = new Font(Font.HELVETICA, 20, Font.BOLD);
			Font bold = new Font(Font.HELVETICA, 10, Font.BOLD);
			Font normal = new Font(Font.HELVETICA, 10);

			document.add(new Paragraph(properties.orgName().isBlank() ? properties.appName()
					: properties.orgName(), titleFont));
			document.add(new Paragraph("TAX INVOICE", bold));
			document.add(new Paragraph(properties.orgAddress(), normal));
			document.add(new Paragraph("GSTIN: " + properties.gstin(), normal));
			document.add(new Paragraph("Phone: " + properties.orgPhone() + "   Email: " + properties.orgEmail(),
					normal));
			document.add(new Paragraph(" "));

			PdfPTable meta = new PdfPTable(2);
			meta.setWidthPercentage(100);
			addCell(meta, "Invoice number", bold);
			addCell(meta, invoice.getInvoiceNumber(), normal);
			addCell(meta, "Issued", bold);
			addCell(meta, invoice.getIssuedAt().atZone(ZoneId.systemDefault()).format(DATE), normal);
			addCell(meta, "Order", bold);
			addCell(meta, "#" + invoice.getOrder().getId(), normal);
			document.add(meta);
			document.add(new Paragraph(" "));

			boolean showGst = invoice.getGstAmount().compareTo(BigDecimal.ZERO) > 0;
			PdfPTable lines = new PdfPTable(showGst
					? new float[] { 5f, 1.5f, 2f, 2.5f, 2f, 2.5f }
					: new float[] { 6f, 2f, 2f, 3f });
			lines.setWidthPercentage(100);
			addCell(lines, "Item", bold);
			addCell(lines, "Qty", bold);
			addCell(lines, "Rate", bold);
			addCell(lines, "Amount", bold);
			if (showGst) {
				addCell(lines, "GST %", bold);
				addCell(lines, "GST", bold);
			}
			for (var line : invoice.getOrder().getLines()) {
				BigDecimal lineTotal = line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity()));
				addCell(lines, line.getProductName(), normal);
				addCell(lines, String.valueOf(line.getQuantity()), normal);
				addCell(lines, money(line.getUnitPrice()), normal);
				addCell(lines, money(lineTotal), normal);
				if (showGst) {
					addCell(lines, TaxMath.normalize(line.getGstPercent()).stripTrailingZeros().toPlainString(), normal);
					addCell(lines, money(TaxMath.amount(lineTotal, line.getGstPercent())), normal);
				}
			}
			document.add(lines);
			document.add(new Paragraph(" "));

			PdfPTable totals = new PdfPTable(2);
			totals.setWidthPercentage(45);
			totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
			addCell(totals, "Subtotal", bold);
			addCell(totals, money(invoice.getSubtotal()), normal);
			if (showGst) {
				addCell(totals, "GST", bold);
				addCell(totals, money(invoice.getGstAmount()), normal);
			}
			addCell(totals, "Grand total", bold);
			addCell(totals, money(invoice.getTotal()), bold);
			document.add(totals);
			if (!showGst) {
				document.add(new Paragraph("GST is not applied to this invoice.", normal));
			}

			document.add(new Paragraph(" "));
			document.add(new Paragraph("Payment is collected separately. This invoice is not a payment receipt.",
					normal));
			document.add(new Paragraph("Questions? Contact " + properties.orgPhone() + " or "
					+ properties.orgEmail(), normal));
			document.close();
		} catch (Exception cause) {
			throw new IllegalStateException("Could not render invoice PDF", cause);
		}
		return out.toByteArray();
	}

	private static void addCell(PdfPTable table, String text, Font font) {
		PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
		cell.setPadding(6f);
		table.addCell(cell);
	}

	private String money(BigDecimal value) {
		return properties.currency() + " " + value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
	}
}
