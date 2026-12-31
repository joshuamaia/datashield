import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileOutputStream;

/** Creates samples/employees.xlsx with synthetic data. See docs/development.md for the command line. */
public class GenerateEmployeesSample {
    public static void main(String[] args) throws Exception {
        try (XSSFWorkbook book = new XSSFWorkbook(); FileOutputStream out = new FileOutputStream(args[0])) {
            CellStyle bold = book.createCellStyle();
            Font font = book.createFont();
            font.setBold(true);
            bold.setFont(font);
            Sheet sheet = book.createSheet("Funcionarios");
            String[] headers = {"matricula", "nome", "cpf", "email", "telefone", "data_nascimento", "salario", "bonus", "setor"};
            Row head = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                head.createCell(i).setCellValue(headers[i]);
                head.getCell(i).setCellStyle(bold);
            }
            String[] sectors = {"Engenharia", "Suporte", "Financeiro"};
            for (int i = 1; i <= 15; i++) {
                Row row = sheet.createRow(i);
                row.createCell(0).setCellValue(1000 + i);
                row.createCell(1).setCellValue("Funcionário Exemplo %02d".formatted(i));
                row.createCell(2).setCellValue(cpf(900 + i));
                row.createCell(3).setCellValue("funcionario%02d@example.com".formatted(i));
                row.createCell(4).setCellValue("(31) 96666-%04d".formatted(i));
                row.createCell(5).setCellValue("%02d/%02d/%d".formatted(i, i % 12 + 1, 1970 + i));
                row.createCell(6).setCellValue(3000 + i * 250);
                row.createCell(7).setCellFormula("G" + (i + 1) + "*0.1");
                row.createCell(8).setCellValue(sectors[i % 3]);
            }
            for (int i = 0; i < headers.length; i++) sheet.setColumnWidth(i, 5200);
            book.getCreationHelper().createFormulaEvaluator().evaluateAll();
            book.write(out);
        }
    }

    private static String cpf(int n) {
        String d = "%09d".formatted(n);
        for (int round = 0; round < 2; round++) {
            int sum = 0;
            for (int i = 0; i < d.length(); i++) sum += (d.charAt(i) - '0') * (d.length() + 1 - i);
            d += sum % 11 < 2 ? 0 : 11 - sum % 11;
        }
        return d.replaceAll("(\\d{3})(\\d{3})(\\d{3})(\\d{2})", "$1.$2.$3-$4");
    }
}
