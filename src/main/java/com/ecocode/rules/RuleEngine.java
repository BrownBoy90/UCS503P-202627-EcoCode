package com.ecocode.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * RuleEngine — loads and manages all EcoCode analysis rules.
 *
 * <p>In Milestone 6 (Gurnoor's track), the RuleEngine will be extended so each
 * rule can also walk the AST / call graph and produce {@code StaticIssue}
 * findings.  For now (M8 / your track), it provides the rule catalogue so the
 * rest of the codebase can refer to rules by ID without magic strings.
 *
 * <p>Usage:
 * <pre>
 *   RuleEngine engine = new RuleEngine();
 *   engine.loadDefaultRules();
 *
 *   for (EcoRule rule : engine.getRules()) {
 *       System.out.println(rule);
 *   }
 * </pre>
 *
 * <p>Rule IDs follow the convention defined in the README:
 * <pre>
 *   EC001  Database call inside loop
 *   EC002  Repeated expensive calculation
 *   EC003  Potential inefficient collection lookup
 *   EC004  Excessive nested loops
 *   EC005  Repeated object allocation
 *   EC006  Blocking operation inside request loop
 *   EC007  Large response object
 *   EC008  Missing pagination
 *   EC009  Duplicate API request
 *   EC010  Unbounded data fetch
 * </pre>
 */
public class RuleEngine {

    /** The full set of loaded rules. Starts empty; call {@link #loadDefaultRules()} to populate. */
    private final List<EcoRule> rules = new ArrayList<>();

    // ------------------------------------------------------------------
    // Rule loading
    // ------------------------------------------------------------------

    /**
     * Populates the rule list with all ten default EcoCode rules (EC001–EC010)
     * exactly as specified in the project README.
     *
     * <p>Call this once before calling {@link #getRules()}.
     */
    public void loadDefaultRules() {

        rules.clear();

        // EC001 — the #1 most important rule; responsible for "N+1 query" bugs
        rules.add(new EcoRule(
                "EC001",
                "Database call inside loop",
                "A repository or database call occurs inside an iteration over a "
                        + "collection.  With N items, this generates N queries instead of "
                        + "one batched query, causing excessive database and CPU usage.",
                EcoRule.SEVERITY_HIGH,
                "Database",
                "Move the database call outside the loop and use a batch query "
                        + "(e.g. findAllById(ids)) to fetch all required records at once."
        ));

        // EC002
        rules.add(new EcoRule(
                "EC002",
                "Repeated expensive calculation",
                "The same computationally expensive value is recalculated on "
                        + "every iteration of a loop even though the inputs do not change.",
                EcoRule.SEVERITY_HIGH,
                "CPU",
                "Extract the calculation to a variable before the loop so it runs "
                        + "once.  Example: move calculate_expensive_value(data) above the "
                        + "for-loop."
        ));

        // EC003
        rules.add(new EcoRule(
                "EC003",
                "Potential inefficient collection lookup",
                "A linear-search collection (e.g. List or array) is used for "
                        + "membership checks inside a loop, giving O(n²) complexity.",
                EcoRule.SEVERITY_MEDIUM,
                "CPU",
                "Replace the List with a Set or Map for O(1) average-case lookups.  "
                        + "Example: convert List<Id> ids to Set<Id> idSet before the loop."
        ));

        // EC004
        rules.add(new EcoRule(
                "EC004",
                "Excessive nested loops",
                "Three or more levels of nested loops over non-trivial collections "
                        + "can result in O(n³) or worse complexity that scales catastrophically.",
                EcoRule.SEVERITY_HIGH,
                "CPU",
                "Refactor to reduce nesting: use maps/sets to avoid inner loops, "
                        + "or decompose into separate O(n log n) passes."
        ));

        // EC005
        rules.add(new EcoRule(
                "EC005",
                "Repeated object allocation",
                "A new object is created on every iteration of a loop even though "
                        + "a single instance could be reused (e.g. DateTimeFormatter, "
                        + "StringBuilder, regex Pattern).",
                EcoRule.SEVERITY_MEDIUM,
                "Memory",
                "Move the allocation outside the loop or use a static final constant.  "
                        + "Example: declare DateTimeFormatter as a static field."
        ));

        // EC006
        rules.add(new EcoRule(
                "EC006",
                "Blocking operation inside request loop",
                "A blocking call (Thread.sleep, I/O, network) occurs inside a loop "
                        + "that runs per-request, serialising what could be concurrent work "
                        + "and inflating response latency.",
                EcoRule.SEVERITY_HIGH,
                "CPU",
                "Parallelise independent blocking calls with CompletableFuture or an "
                        + "async framework, or restructure the logic to avoid blocking per item."
        ));

        // EC007
        rules.add(new EcoRule(
                "EC007",
                "Large response object",
                "An API endpoint returns a payload significantly larger than what "
                        + "the client actually uses, wasting bandwidth, server serialisation "
                        + "time, and client processing.",
                EcoRule.SEVERITY_MEDIUM,
                "Network",
                "Use a DTO / projection to return only the fields the client needs.  "
                        + "Consider GraphQL or sparse fieldsets if multiple clients have "
                        + "different field requirements."
        ));

        // EC008
        rules.add(new EcoRule(
                "EC008",
                "Missing pagination",
                "An API or query retrieves a potentially unbounded dataset in a "
                        + "single request without page/limit parameters.",
                EcoRule.SEVERITY_HIGH,
                "Database",
                "Add page and limit (or cursor) parameters.  Use Spring Data's "
                        + "Pageable or a LIMIT/OFFSET clause in the query."
        ));

        // EC009
        rules.add(new EcoRule(
                "EC009",
                "Duplicate API request",
                "The same external API endpoint is called multiple times within a "
                        + "single page load or request cycle, fetching the same data more "
                        + "than once.",
                EcoRule.SEVERITY_MEDIUM,
                "Network",
                "Cache the result of the first call in a local variable or "
                        + "short-lived cache (e.g. request-scoped bean) and reuse it."
        ));

        // EC010
        rules.add(new EcoRule(
                "EC010",
                "Unbounded data fetch",
                "A query or API call fetches an entire table or collection without "
                        + "any filter, condition, or limit, regardless of how large the "
                        + "dataset has grown.",
                EcoRule.SEVERITY_HIGH,
                "Database",
                "Add a WHERE clause, date-range filter, or LIMIT to the query.  "
                        + "If full data is genuinely needed, use a streaming or batch approach "
                        + "rather than loading everything into memory at once."
        ));
    }

    // ------------------------------------------------------------------
    // Accessors
    // ------------------------------------------------------------------

    /**
     * Returns an unmodifiable view of the loaded rules.
     *
     * @return list of {@link EcoRule} objects; empty if
     *         {@link #loadDefaultRules()} has not been called yet
     */
    public List<EcoRule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    /**
     * Looks up a rule by its ID.
     *
     * @param id the rule ID, e.g. {@code "EC001"}
     * @return the matching rule, or {@code null} if not found
     */
    public EcoRule findById(String id) {
        for (EcoRule rule : rules) {
            if (rule.getId().equals(id)) {
                return rule;
            }
        }
        return null;
    }

    /**
     * Returns the total number of rules loaded.
     */
    public int getRuleCount() {
        return rules.size();
    }
}
