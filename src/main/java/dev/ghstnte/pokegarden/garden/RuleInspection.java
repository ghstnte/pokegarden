package dev.ghstnte.pokegarden.garden;

import dev.ghstnte.pokegarden.ecology.GardenSnapshot;
import dev.ghstnte.pokegarden.ecology.RequirementEvaluator;
import dev.ghstnte.pokegarden.ecology.RequirementResult;
import dev.ghstnte.pokegarden.ecology.SpeciesRules;

final class RuleInspection {
    private RuleInspection() {
    }

    static String describe(SpeciesRules rules, GardenSnapshot snapshot) {
        StringBuilder report = new StringBuilder(rules.species());
        report.append("\nAppearance ");
        append(report, 0, RequirementEvaluator.evaluate(rules.appearance(), snapshot));
        report.append("\nVisit ");
        append(report, 0, RequirementEvaluator.evaluate(rules.visit(), snapshot));
        report.append("\nResident ");
        append(report, 0, RequirementEvaluator.evaluate(rules.resident(), snapshot));
        return report.toString();
    }

    private static void append(StringBuilder report, int depth, RequirementResult result) {
        boolean unavailable = result.status() == RequirementResult.Status.UNKNOWN && result.children().isEmpty();
        report.append(result.label()).append(": ")
                .append(unavailable ? "?" : result.current()).append(" / ").append(result.target())
                .append(" ").append(result.status()).append(" (").append(result.reason()).append(")");
        for (RequirementResult child : result.children()) {
            report.append("\n").append("  ".repeat(depth + 1));
            append(report, depth + 1, child);
        }
    }
}
