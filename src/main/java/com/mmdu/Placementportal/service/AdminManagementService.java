package com.mmdu.Placementportal.service;

import com.mmdu.Placementportal.dto.CreateAdminDto;
import com.mmdu.Placementportal.model.*;
import com.mmdu.Placementportal.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminManagementService {

    private final UserRepository           userRepository;
    private final AdminDetailsRepository   adminDetailsRepository;
    private final StudentDetailsRepository studentDetailsRepository;
    private final PasswordEncoder          passwordEncoder;
    private final EmailService             emailService;
    private final SmsService               smsService;

    // ── CREATE ADMIN ──────────────────────────────────────────────
    public void createAdmin(CreateAdminDto dto) {

        if (userRepository.findByEmail(dto.getEmail()).isPresent()) {
            throw new RuntimeException("Email already registered: " + dto.getEmail());
        }

        String rawPassword = generatePassword();

        User user = User.builder()
                .username(dto.getEmail())
                .email(dto.getEmail())
                .password(passwordEncoder.encode(rawPassword))
                .role(Role.ROLE_ADMIN)
                .enabled(true)
                .firstLogin(true)
                .build();
        userRepository.save(user);

        AdminDetails details = AdminDetails.builder()
                .fullName(dto.getFullName())
                .department(dto.getDepartment())
                .phone(dto.getPhone())
                .manualCreationLimit(dto.getManualCreationLimit() > 0
                        ? dto.getManualCreationLimit() : 30)
                .manualCreationUsed(0)
                .user(user)
                .build();
        adminDetailsRepository.save(details);

        emailService.sendAccountCreatedEmail(
                dto.getEmail(),
                dto.getEmail(),
                rawPassword,
                "Admin",
                dto.getFullName()
        );
    }

    // ── CREATE STUDENT MANUALLY (with quota check) ────────────────
    public void createStudentManually(
            String rollNo,
            String fullName,
            String email,
            String phone,
            String branch,
            String batch,
            String section,
            Float cgpa,
            String dob,
            User createdByAdmin) {

        // 1. Quota check
        AdminDetails adminDetails = adminDetailsRepository
                .findByUser(createdByAdmin)
                .orElseThrow(() -> new RuntimeException("Admin details not found"));

        if (adminDetails.getManualCreationUsed() >= adminDetails.getManualCreationLimit()) {
            throw new RuntimeException(
                    "Manual creation limit reached! (" +
                            adminDetails.getManualCreationLimit() + "/" +
                            adminDetails.getManualCreationLimit() +
                            "). Contact SuperAdmin to increase your limit.");
        }

        // 2. Duplicate checks
        if (studentDetailsRepository.existsByRollNo(rollNo)) {
            throw new RuntimeException("Roll number already exists: " + rollNo);
        }
        if (email != null && !email.isBlank()
                && userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email already registered: " + email);
        }

        // 3. Password = DOB if provided, else rollNo
        String rawPassword = (dob != null && !dob.isBlank()) ? dob : rollNo;
        String userEmail   = (email != null && !email.isBlank())
                ? email : rollNo + "@mmdu.student";

        // 4. Create User
        User user = User.builder()
                .username(rollNo)
                .email(userEmail)
                .password(passwordEncoder.encode(rawPassword))
                .role(Role.ROLE_STUDENT)
                .enabled(true)
                .firstLogin(true)
                .build();
        userRepository.save(user);

        // 5. Create StudentDetails
        StudentDetails sd = StudentDetails.builder()
                .rollNo(rollNo)
                .fullName(fullName)
                .email(userEmail)
                .phone(phone)
                .branch(branch)
                .batch(batch)
                .section(section)
                .cgpa(cgpa)
                .dateOfBirth(dob)
                .user(user)
                .build();
        studentDetailsRepository.save(sd);

        // 6. Increment quota
        adminDetails.setManualCreationUsed(adminDetails.getManualCreationUsed() + 1);
        adminDetailsRepository.save(adminDetails);

        // 7. Notify student via Email + SMS
        if (email != null && !email.isBlank() && email.contains("@")) {
            emailService.sendAccountCreatedEmail(
                    email, rollNo, rawPassword, "Student",
                    fullName != null ? fullName : rollNo);
        }
        if (phone != null && !phone.isBlank()) {
            smsService.sendSms(phone,
                    "Welcome to MMDU Placement Portal! " +
                            "Your account has been created. " +
                            "Username: " + rollNo +
                            " | Password: " + rawPassword +
                            " | Login: http://localhost:8081/login - MMDU TPD");
        }
    }

    // ── GET QUOTA INFO ────────────────────────────────────────────
    public AdminDetails getAdminDetails(User user) {
        return adminDetailsRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Admin details not found"));
    }

    // ── GET ALL ADMINS ────────────────────────────────────────────
    public List<AdminDetails> getAllAdmins() {
        return adminDetailsRepository.findAllByOrderByIdDesc();
    }

    // ── GET ADMIN BY ID ───────────────────────────────────────────
    public AdminDetails getAdminById(Long id) {
        return adminDetailsRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
    }

    // ── BLOCK / UNBLOCK ───────────────────────────────────────────
    public void toggleAdminStatus(Long adminDetailsId) {
        AdminDetails admin = adminDetailsRepository.findById(adminDetailsId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        User user = admin.getUser();
        user.setEnabled(!user.isEnabled());
        userRepository.save(user);
    }

    // ── DELETE ADMIN ──────────────────────────────────────────────
    public void deleteAdmin(Long adminDetailsId) {
        AdminDetails admin = adminDetailsRepository.findById(adminDetailsId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        adminDetailsRepository.delete(admin);
        userRepository.delete(admin.getUser());
    }

    // ── UPDATE LIMIT ──────────────────────────────────────────────
    public void updateCreationLimit(Long adminDetailsId, int newLimit) {
        AdminDetails admin = adminDetailsRepository.findById(adminDetailsId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        admin.setManualCreationLimit(newLimit);
        adminDetailsRepository.save(admin);
    }

    // ── UPDATE ADMIN ──────────────────────────────────────────────
    public void updateAdmin(Long adminDetailsId, String fullName,
                            String department, String phone) {
        AdminDetails admin = adminDetailsRepository.findById(adminDetailsId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        admin.setFullName(fullName);
        admin.setDepartment(department);
        admin.setPhone(phone);
        adminDetailsRepository.save(admin);
    }

    // ── RESET ADMIN PASSWORD ──────────────────────────────────────
    public void resetAdminPassword(Long adminDetailsId) {
        AdminDetails admin = adminDetailsRepository.findById(adminDetailsId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));

        String newPassword = generatePassword();

        User user = admin.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setFirstLogin(true);
        userRepository.save(user);

        emailService.sendSimpleEmail(
                user.getEmail(),
                "MMDU Placement Portal — Password Reset",
                "Dear " + admin.getFullName() + ",\n\n" +
                        "Your password has been reset by the Super Admin.\n\n" +
                        "New Password: " + newPassword + "\n\n" +
                        "Login at: http://localhost:8081/login\n" +
                        "Please change your password after login.\n\n" +
                        "Regards,\nMMDU Training & Placement Department"
        );
    }

    // ── CHANGE OWN PASSWORD ───────────────────────────────────────
    public void changePassword(String username, String oldPassword, String newPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("Current password is incorrect.");
        }
        if (newPassword.length() < 6) {
            throw new RuntimeException("New password must be at least 6 characters.");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setFirstLogin(false);
        userRepository.save(user);
    }

    // ── HELPER: Random Password ───────────────────────────────────
    private String generatePassword() {
        String chars = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789@#$";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            sb.append(chars.charAt((int) (Math.random() * chars.length())));
        }
        return sb.toString();
    }
    public void sendPasswordResetEmail(StudentDetails s, String newPassword) {
        emailService.sendSimpleEmail(s.getEmail(),
                "MMDU Placement Portal — Password Reset",
                "Dear " + (s.getFullName() != null ? s.getFullName() : s.getRollNo()) + ",\n\n" +
                        "Your password has been reset.\n\n" +
                        "Username: " + s.getRollNo() + "\n" +
                        "New Password: " + newPassword + "\n\n" +
                        "Login: http://localhost:8081/login\n\n" +
                        "Regards,\nMMDU Training & Placement Department");
    }

    public void sendPasswordResetSms(StudentDetails s, String newPassword) {
        smsService.sendSms(s.getPhone(),
                "MMDU Portal: Password reset. " +
                        "Username: " + s.getRollNo() +
                        " | Password: " + newPassword +
                        " | Login: http://localhost:8081/login - MMDU TPD");
    }
}