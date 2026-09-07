# EcoCode - UCS503P Project Repository

This repository follows the UCS503P 2026-27 ODD project-template organization.

## Repository layout

- `project-proposal/` - LaTeX source for the proposal stage.
- `project-report-prototype-stage/` - LaTeX source for the current prototype-stage report.
- `project-report-final/` - reserved for the final-stage report.
- `journals/` - individual contribution journals, one folder per team member.
- `code/` - project source code / build instructions.
- `docs/` - Markdown documentation used by the MkDocs site.
- `assets/` - shared repository assets.

## Current EcoCode prototype

EcoCode currently implements Iterations 1-3:

1. Foundation - Gradle, ProjectIndexer, JavaParser, ProjectModel.
2. Static relationships - method-call extraction, lightweight symbol resolution, CallGraph.
3. Rule engine - EcoRule, RuleEngine, EC101-EC108, tests and rule-validation work.

The rule set is implemented but still undergoing testing, threshold tuning and false-positive refinement. Findings are therefore presented as review candidates rather than confirmed performance defects.

## Build the prototype-stage LaTeX report

```shell
cd project-report-prototype-stage
xelatex main.tex
xelatex main.tex
```

The submitted source file is `project-report-prototype-stage/main.tex`.

## Documentation

The `docs` folder contains Markdown documentation. If the environment from the course template is installed, run:

```shell
make docs
```

## Journals

Individual journals are stored under `journals/<team-member>/`. Each journal entry should describe a concrete contribution, problem, observation, decision, fix or validation result rather than only listing generic team activity.


## Team

| Name | Roll Number |
|---|---|
| Gurnoor Singh Sodhi | 1024030387 |
| Rakesh | 1024030393 |
| Manav | 1024030398 |
