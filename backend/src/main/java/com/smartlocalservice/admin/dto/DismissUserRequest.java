package com.smartlocalservice.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class DismissUserRequest {

    @NotBlank
    @Pattern(regexp = "SUSPEND|BAN", message = "action must be SUSPEND or BAN")
    private String action;

    private String reason;

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
