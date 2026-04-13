package com.mmdu.Placementportal.dto;

import lombok.Data;

@Data
public class CreateAdminDto {
    private String fullName;
    private String email;
    private String phone;
    private String department;
    private int manualCreationLimit;
}