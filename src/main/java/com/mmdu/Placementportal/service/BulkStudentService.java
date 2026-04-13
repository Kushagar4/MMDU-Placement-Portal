package com.mmdu.Placementportal.service;

import com.mmdu.Placementportal.dto.BulkCreateRangeDto;
import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.*;

@Service
@RequiredArgsConstructor
public class BulkStudentService {

    private final UserRepository            userRepository;
    private final StudentDetailsRepository  studentDetailsRepository;
    private final PasswordEncoder           passwordEncoder;
    private final EmailService              emailService;

    // ── RESULT DTO ────────────────────────────────────────────────
    public record BulkResult(int created, int skipped, List<String> skippedRolls) {}

    // ════════════════════════════════════════════════════════════════
    // METHOD 1 — RANGE BASED
    // ════════════════════════════════════════════════════════════════
    public BulkResult createByRange(BulkCreateRangeDto dto) {

        int created = 0, skipped = 0;
        List<String> skippedRolls = new ArrayList<>();

        for (long roll = dto.getStartRollNo();
             roll <= dto.getEndRollNo(); roll++) {

            String rollNo = String.valueOf(roll);

            // Skip if already exists
            if (studentDetailsRepository.existsByRollNo(rollNo)) {
                skipped++;
                skippedRolls.add(rollNo);
                continue;
            }

            // Default password = DOB if provided, else rollNo itself
            String rawPassword = (dto.getDefaultDob() != null
                    && !dto.getDefaultDob().isBlank())
                    ? dto.getDefaultDob()
                    : rollNo;

            // Create User
            User user = User.builder()
                    .username(rollNo)
                    .email(rollNo + "@mmdu.student")  // placeholder
                    .password(passwordEncoder.encode(rawPassword))
                    .role(Role.ROLE_STUDENT)
                    .enabled(true)
                    .firstLogin(true)
                    .build();
            userRepository.save(user);

            // Create StudentDetails
            StudentDetails sd = StudentDetails.builder()
                    .rollNo(rollNo)
                    .branch(dto.getBranch())
                    .batch(dto.getBatch())
                    .section(dto.getSection())
                    .dateOfBirth(dto.getDefaultDob())
                    .user(user)
                    .build();
            studentDetailsRepository.save(sd);

            created++;
        }

        return new BulkResult(created, skipped, skippedRolls);
    }

    // ════════════════════════════════════════════════════════════════
    // METHOD 2 — EXCEL IMPORT
    // ════════════════════════════════════════════════════════════════
    public BulkResult createFromExcel(MultipartFile file) throws Exception {

        int created = 0, skipped = 0;
        List<String> skippedRolls = new ArrayList<>();

        try (InputStream is = file.getInputStream();
             Workbook wb = new XSSFWorkbook(is)) {

            Sheet sheet = wb.getSheetAt(0);

            // Skip header row (row 0)
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;

                String rollNo  = getCellValue(row, 0);
                String name    = getCellValue(row, 1);
                String email   = getCellValue(row, 2);
                String phone   = getCellValue(row, 3);
                String branch  = getCellValue(row, 4);
                String batch   = getCellValue(row, 5);
                String dob     = getCellValue(row, 6); // ddMMyyyy
                String cgpaStr = getCellValue(row, 7);
                String section = getCellValue(row, 8);

                if (rollNo == null || rollNo.isBlank()) continue;

                // Skip duplicate
                if (studentDetailsRepository.existsByRollNo(rollNo)) {
                    skipped++;
                    skippedRolls.add(rollNo);
                    continue;
                }

                // Skip duplicate email
                if (email != null && !email.isBlank()
                        && userRepository.findByEmail(email).isPresent()) {
                    skipped++;
                    skippedRolls.add(rollNo + "(dup email)");
                    continue;
                }

                String rawPassword = (dob != null && !dob.isBlank())
                        ? dob : rollNo;

                String userEmail = (email != null && !email.isBlank())
                        ? email : rollNo + "@mmdu.student";

                User user = User.builder()
                        .username(rollNo)
                        .email(userEmail)
                        .password(passwordEncoder.encode(rawPassword))
                        .role(Role.ROLE_STUDENT)
                        .enabled(true)
                        .firstLogin(true)
                        .build();
                userRepository.save(user);

                Float cgpa = null;
                try { cgpa = Float.parseFloat(cgpaStr); } catch (Exception ignored) {}

                StudentDetails sd = StudentDetails.builder()
                        .rollNo(rollNo)
                        .fullName(name)
                        .email(userEmail)
                        .phone(phone)
                        .branch(branch)
                        .batch(batch)
                        .section(section)
                        .dateOfBirth(dob)
                        .cgpa(cgpa)
                        .user(user)
                        .build();
                studentDetailsRepository.save(sd);

                // Send email if real email provided
                if (email != null && !email.isBlank()
                        && email.contains("@")) {
                    emailService.sendAccountCreatedEmail(
                            email, rollNo, rawPassword, "Student", name
                    );
                }

                created++;
            }
        }

        return new BulkResult(created, skipped, skippedRolls);
    }

    // ── Helper ────────────────────────────────────────────────────
    private String getCellValue(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) return null;
        return switch (cell.getCellType()) {
            case STRING  -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default      -> null;
        };
    }
}