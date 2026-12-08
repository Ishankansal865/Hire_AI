package com.hireai.entity.enums;

public enum MeetingMode {
    ONLINE("Online"), IN_PERSON("In person"), PHONE("Phone call");

    private final String label;

    MeetingMode(String label) { this.label = label; }

    public String label() { return label; }
}
