package com.taskflow.service.impl;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.taskflow.dto.task.TaskResponse;
import com.taskflow.exception.BadRequestException;
import com.taskflow.service.ExportService;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ExportServiceImpl implements ExportService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    public byte[] exportTasksToPdf(String userFullName, List<TaskResponse> tasks) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 32, 32);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(30, 41, 59));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(100, 116, 139));
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(15, 23, 42));

            Paragraph title = new Paragraph("TaskFlow - Personal Task Export", titleFont);
            title.setSpacingAfter(4);
            doc.add(title);

            Paragraph meta = new Paragraph(
                "Owner: " + userFullName + "   |   Generated: " + LocalDateTime.now().format(TS_FMT)
                    + "   |   Total Tasks: " + tasks.size(),
                subFont
            );
            meta.setSpacingAfter(14);
            doc.add(meta);

            PdfPTable table = new PdfPTable(new float[]{2.5f, 1.4f, 1.0f, 1.2f, 1.2f, 1.1f, 1.6f});
            table.setWidthPercentage(100);

            String[] headers = {"Title", "Category", "Priority", "Status", "Due Date", "Subtasks", "Recurrence"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
                cell.setBackgroundColor(new Color(79, 70, 229));
                cell.setPadding(6);
                table.addCell(cell);
            }

            for (TaskResponse t : tasks) {
                addPdfCell(table, t.title(), cellFont);
                addPdfCell(table, t.categoryName() != null ? t.categoryName() : "Uncategorized", cellFont);
                addPdfCell(table, t.priority().name(), cellFont);
                addPdfCell(table, t.status().name(), cellFont);
                addPdfCell(table, t.dueDate() != null ? t.dueDate().toString() : "-", cellFont);
                addPdfCell(table, t.subtaskCompleted() + "/" + t.subtaskTotal(), cellFont);
                addPdfCell(table, t.recurrenceType() != null ? t.recurrenceType().name() : "NONE", cellFont);
            }

            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new BadRequestException("Failed to generate PDF export: " + ex.getMessage());
        }
    }

    private static void addPdfCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "", font));
        cell.setPadding(5);
        cell.setBorderColor(new Color(226, 232, 240));
        table.addCell(cell);
    }

    @Override
    public byte[] exportTasksToExcel(List<TaskResponse> tasks) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("TaskFlow Tasks");

            CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] cols = {
                "ID", "Title", "Description", "Category", "Priority", "Status",
                "Start Date", "Due Date", "Due Time", "Subtasks", "Recurrence", "Overdue"
            };
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(cols[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (TaskResponse t : tasks) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(t.id());
                row.createCell(1).setCellValue(t.title());
                row.createCell(2).setCellValue(t.description() != null ? t.description() : "");
                row.createCell(3).setCellValue(t.categoryName() != null ? t.categoryName() : "Uncategorized");
                row.createCell(4).setCellValue(t.priority().name());
                row.createCell(5).setCellValue(t.status().name());
                row.createCell(6).setCellValue(t.startDate() != null ? t.startDate().toString() : "");
                row.createCell(7).setCellValue(t.dueDate() != null ? t.dueDate().toString() : "");
                row.createCell(8).setCellValue(t.dueTime() != null ? t.dueTime().toString() : "");
                row.createCell(9).setCellValue(t.subtaskCompleted() + "/" + t.subtaskTotal());
                row.createCell(10).setCellValue(t.recurrenceType() != null ? t.recurrenceType().name() : "NONE");
                row.createCell(11).setCellValue(t.overdue() ? "Yes" : "No");
            }

            for (int i = 0; i < cols.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BadRequestException("Failed to generate Excel export: " + ex.getMessage());
        }
    }
}
