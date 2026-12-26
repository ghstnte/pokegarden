package dev.ghstnte.pokegarden.ecology;

import java.util.List;

public record RequirementResult(String label, Status status, int current, int target,
                                String reason, List<RequirementResult> children) {
    public enum Status { PASS, FAIL, UNKNOWN }

    public RequirementResult {
        children = List.copyOf(children);
    }

    public boolean passed() {
        return status == Status.PASS;
    }
}
