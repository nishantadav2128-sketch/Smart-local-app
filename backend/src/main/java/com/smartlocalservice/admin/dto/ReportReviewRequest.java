package com.smartlocalservice.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class ReportReviewRequest {

    @NotBlank
    @Pattern(regexp = "NO_ACTION|DISMISS_USER", message = "action must be NO_ACTION or DISMISS_USER")
    private String action;

    private String note;

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
