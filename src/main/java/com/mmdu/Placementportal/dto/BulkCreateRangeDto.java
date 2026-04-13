package com.mmdu.Placementportal.dto;

import lombok.Data;

@Data
public class BulkCreateRangeDto {
    private long startRollNo;   // e.g. 11232701
    private long endRollNo;     // e.g. 11232891
    private String branch;      // e.g. "CSE"
    private String batch;       // e.g. "2023-2027"
    private String section;     // e.g. "A"
    private String defaultDob;  // e.g. "01012003" — used as default password
}