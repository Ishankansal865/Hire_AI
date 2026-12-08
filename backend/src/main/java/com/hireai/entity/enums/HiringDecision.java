package com.hireai.entity.enums;

public enum HiringDecision {
    STRONG_HIRE, HIRE, HOLD, NO_HIRE;

    public static HiringDecision fromScore(double composite) {
        if (composite >= 85) return STRONG_HIRE;
        if (composite >= 70) return HIRE;
        if (composite >= 55) return HOLD;
        return NO_HIRE;
    }
}
