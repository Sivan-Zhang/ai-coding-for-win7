package com.company.aicoding.account;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.time.Instant;

final class EmployeeWorkbook {
    static final int MAX_BYTES = 4 * 1024 * 1024;
    static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String[] HEADERS = {"工号", "姓名", "部门"};

    static byte[] template() throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = book.createSheet("员工名单");
            sheet.createFreezePane(0, 1);
            CellStyle text = book.createCellStyle();
            text.setDataFormat(book.createDataFormat().getFormat("@"));
            sheet.setDefaultColumnStyle(0, text);
            CellStyle heading = book.createCellStyle();
            heading.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            heading.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            Font font = book.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            heading.setFont(font);
            Row header = sheet.createRow(0);
            for (int column = 0; column < HEADERS.length; column++) {
                Cell cell = header.createCell(column);
                cell.setCellValue(HEADERS[column]);
                cell.setCellStyle(heading);
                sheet.setColumnWidth(column, (column == 2 ? 28 : 20) * 256);
            }
            book.write(output);
            return output.toByteArray();
        }
    }

    static ArrayNode read(byte[] bytes, ObjectMapper json) throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            if (book.getNumberOfSheets() == 0) throw new IOException("Excel 文件没有工作表。");
            Sheet sheet = book.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Row header = sheet.getRow(0);
            if (!HEADERS[0].equals(value(header, 0, formatter)) || !HEADERS[1].equals(value(header, 1, formatter))
                    || (!value(header, 2, formatter).isEmpty() && !HEADERS[2].equals(value(header, 2, formatter)))) {
                throw new IOException("请使用模板，第一行依次填写工号、姓名、部门。");
            }
            if (sheet.getLastRowNum() > 10000) throw new IOException("每次最多导入 10000 行。");
            ArrayNode members = json.createArrayNode();
            for (int index = 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                String number = value(row, 0, formatter), name = value(row, 1, formatter), department = value(row, 2, formatter);
                if (number.isEmpty() && name.isEmpty() && department.isEmpty()) continue;
                members.addObject().put("employeeNo", number).put("name", name)
                        .put("department", department).put("row", index + 1);
            }
            return members;
        } catch (RuntimeException malformed) {
            throw new IOException("无法读取 Excel 文件，请另存为 .xlsx 后重试。", malformed);
        }
    }

    static byte[] statistics(List<Map<String,Object>> employees) throws IOException {
        String[] keys={"username","name","department","activeSeconds","codingSeconds","databaseSeconds",
                "officeSeconds","otherSeconds","lastSeen","coding","database","requests","failures"};
        String[] titles={"工号","姓名","部门","有效秒数","智码秒数","数据库秒数","办公秒数","其他秒数",
                "最近活跃时间（UTC）","智码次数","数据库次数","模型请求","请求失败"};
        try (XSSFWorkbook book=new XSSFWorkbook(); ByteArrayOutputStream output=new ByteArrayOutputStream()) {
            Sheet sheet=book.createSheet("使用统计");
            sheet.createFreezePane(0,1);
            Row header=sheet.createRow(0);
            for(int i=0;i<titles.length;i++){
                header.createCell(i).setCellValue(titles[i]);
                sheet.setColumnWidth(i,(i==8?28:17)*256);
            }
            int index=1;
            for(Map<String,Object> employee:employees){
                Row row=sheet.createRow(index++);
                for(int i=0;i<keys.length;i++){
                    Object value=employee.get(keys[i]);
                    Cell cell=row.createCell(i);
                    if(i==8&&value instanceof Number){
                        long time=((Number)value).longValue();
                        if(time>0)cell.setCellValue(Instant.ofEpochMilli(time).toString());
                    }else if(value instanceof Number)cell.setCellValue(((Number)value).doubleValue());
                    else if(value!=null)cell.setCellValue(value.toString());
                }
            }
            sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0,index-1,0,keys.length-1));
            book.write(output);
            return output.toByteArray();
        }
    }

    private static String value(Row row, int column, DataFormatter formatter) throws IOException {
        Cell cell = row == null ? null : row.getCell(column);
        if (cell == null) return "";
        if (cell.getCellType() == CellType.FORMULA || cell.getCellType() == CellType.ERROR) {
            throw new IOException("第 " + (row.getRowNum() + 1) + " 行含公式或错误值，请改成普通文本。");
        }
        return formatter.formatCellValue(cell).trim();
    }

    private EmployeeWorkbook() {}
}
