package com.applyguard.dto;

public class MismatchDTO {
    private String field;
    private String details;

    public MismatchDTO() {}

    public MismatchDTO(String field, String details) {
        this.field = field;
        this.details = details;
    }

    public String getField() { return field; }
    public void setField(String field) { this.field = field; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
}
