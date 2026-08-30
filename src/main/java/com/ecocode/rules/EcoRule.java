package com.ecocode.rules;

/**
 * EcoRule — represents one deterministic analysis rule in the EcoCode Rule Engine.
 *
 * <p>Each rule has:
 * <ul>
 *   <li>{@code id}             — unique identifier, e.g. {@code "EC001"}
 *   <li>{@code name}           — short human-readable title
 *   <li>{@code description}    — what the rule detects
 *   <li>{@code severity}       — HIGH / MEDIUM / LOW
 *   <li>{@code category}       — e.g. "Database", "CPU", "Memory", "Network"
 *   <li>{@code recommendation} — what the developer should do to fix it
 * </ul>
 *
 * <p>These rules map directly to the Rule Engine table in the README:
 * <pre>
 *   EC001  Database call inside loop
 *   EC002  Repeated expensive calculation
 *   EC003  Potential inefficient collection lookup
 *   ...
 * </pre>
 *
 * <p>Rules are created and loaded by {@link RuleEngine#loadDefaultRules()}.
 * In a later milestone (M6 / M14), each rule will also hold a reference to
 * an {@code Analyzer} or {@code Visitor} that walks the AST and applies the
 * rule.  For now the data model is sufficient to get the Rule Engine wired up.
 */
public class EcoRule {

    // ------------------------------------------------------------------
    // Severity constants — avoids magic strings throughout the codebase
    // ------------------------------------------------------------------

    /** A problem that almost certainly causes significant waste at scale. */
    public static final String SEVERITY_HIGH   = "HIGH";

    /** A problem that may cause noticeable waste depending on data volume. */
    public static final String SEVERITY_MEDIUM = "MEDIUM";

    /** A minor inefficiency or style concern. */
    public static final String SEVERITY_LOW    = "LOW";

    // ------------------------------------------------------------------
    // Fields
    // ------------------------------------------------------------------

    /** Unique rule identifier, e.g. {@code "EC001"}. */
    private final String id;

    /** Short human-readable rule name, e.g. {@code "Database call inside loop"}. */
    private final String name;

    /**
     * Full description of what the rule looks for and why it matters.
     * Shown in the analysis report.
     */
    private final String description;

    /** Severity level — use the {@code SEVERITY_*} constants above. */
    private final String severity;

    /** Broad category the rule belongs to (Database, CPU, Memory, Network, Code). */
    private final String category;

    /**
     * Human-readable fix suggestion shown to the developer.
     * Should be concrete and actionable, never vague.
     * Example: "Move the repository call outside the loop, or use a batch query."
     */
    private final String recommendation;

    // ------------------------------------------------------------------
    // Constructor
    // ------------------------------------------------------------------

    /**
     * Creates a fully specified EcoRule.
     *
     * @param id             unique rule ID (e.g. "EC001")
     * @param name           short title (e.g. "Database call inside loop")
     * @param description    what the rule detects
     * @param severity       HIGH / MEDIUM / LOW
     * @param category       broad category (Database, CPU, Memory, Network, Code)
     * @param recommendation actionable fix suggestion
     */
    public EcoRule(
            String id,
            String name,
            String description,
            String severity,
            String category,
            String recommendation) {

        this.id             = id;
        this.name           = name;
        this.description    = description;
        this.severity       = severity;
        this.category       = category;
        this.recommendation = recommendation;
    }

    // ------------------------------------------------------------------
    // Getters
    // ------------------------------------------------------------------

    public String getId()             { return id; }
    public String getName()           { return name; }
    public String getDescription()    { return description; }
    public String getSeverity()       { return severity; }
    public String getCategory()       { return category; }
    public String getRecommendation() { return recommendation; }

    // ------------------------------------------------------------------
    // toString — useful when printing rule lists in test output
    // ------------------------------------------------------------------

    @Override
    public String toString() {
        return "[" + id + " | " + severity + "] " + name
                + " (" + category + ")";
    }
}
