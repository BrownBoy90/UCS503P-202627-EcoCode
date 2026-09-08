package com.ecocode.analyzer.rules;

import com.ecocode.analyzer.CallGraph;
import com.ecocode.analyzer.ProjectModel;
import com.ecocode.model.StaticIssue;

import java.util.*;

/**
 * Core execution engine that orchestrates deterministic rule analysis over the parsed AST project model and call graph.
 */
public class RuleEngine {

    private final List<EcoRule> rules;

    public RuleEngine() {
        this.rules = List.of(
            new EC101_RepeatedCallInLoop(),
            new EC102_StringConcatInLoop(),
            new EC103_CollectionLookupInLoop(),
            new EC104_UnboundedCollection(),
            new EC105_RepeatedAllocationHotPath(),
            new EC106_DeepCallChain(),
            new EC107_ResourceHandling(),
            new EC108_DuplicateComputation()
        );
    }

    public RuleEngine(List<EcoRule> rules) {
        this.rules = rules != null ? rules : List.of();
    }

    public List<StaticIssue> analyze(ProjectModel model, CallGraph callGraph) {
        List<StaticIssue> allIssues = new ArrayList<>();
        for (EcoRule rule : rules) {
            allIssues.addAll(rule.analyze(model, callGraph));
        }
        return allIssues;
    }

    public List<EcoRule> getRules() {
        return Collections.unmodifiableList(rules);
    }
}
