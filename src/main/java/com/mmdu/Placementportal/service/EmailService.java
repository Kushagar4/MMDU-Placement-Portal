package com.mmdu.Placementportal.service;

import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    public void sendAccountCreatedEmail(String toEmail,
                                        String username,
                                        String password,
                                        String role,
                                        String name) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(toEmail);
            msg.setSubject("MMDU Placement Portal — Your Account Details");
            msg.setText(
                    "Dear " + name + ",\n\n" +
                            "Your " + role + " account has been created on MMDU Placement Portal.\n\n" +
                            "Username: " + username + "\n" +
                            "Password: " + password + "\n\n" +
                            "Login at: http://localhost:8081/login\n" +
                            "Please change your password after first login.\n\n" +
                            "Regards,\nMMDU Training & Placement Department"
            );
            mailSender.send(msg);
        } catch (Exception e) {
            System.err.println("Email send failed: " + e.getMessage());
        }
    }

    public void sendSimpleEmail(String to, String subject, String body) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
        } catch (Exception e) {
            System.err.println("Email send failed: " + e.getMessage());
        }
    }
}