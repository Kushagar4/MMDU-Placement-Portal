package com.mmdu.Placementportal.controller;

import com.mmdu.Placementportal.model.Role;
import com.mmdu.Placementportal.repository.StudentDetailsRepository;
import com.mmdu.Placementportal.repository.UserRepository;
import com.mmdu.Placementportal.service.JobService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository           userRepository;
    private final PasswordEncoder          passwordEncoder;
    private final JobService               jobService;
    private final StudentDetailsRepository studentDetailsRepository;

    @GetMapping("/login")
    public String loginPage(
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String logout,
            Model model) {
        if (error  != null) model.addAttribute("error",   "Invalid username or password.");
        if (logout != null) model.addAttribute("message", "Logged out successfully.");
        return "login";
    }

    @GetMapping("/superadmin/dashboard")
    public String superAdminDashboard(Model model) {
        model.addAttribute("totalStudents",
                userRepository.countByRole(Role.ROLE_STUDENT));
        model.addAttribute("totalAdmins",
                userRepository.countByRole(Role.ROLE_ADMIN));
        model.addAttribute("totalJobs",
                jobService.getAllJobs().size());
        model.addAttribute("openJobs",
                jobService.getOpenJobs().size());
        model.addAttribute("placedStudents",
                studentDetailsRepository.countByPlacedTrue());
        return "superadmin-dashboard";
    }




}