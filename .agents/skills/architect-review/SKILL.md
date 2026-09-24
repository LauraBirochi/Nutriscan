---
name: architect-review
description: "Comprehensive architecture review across 22 criteria. Launches 17 parallel agents, each writing results to .review/ folder. Produces a summary report with scores."
argument-hint: "Optional: project language, analysis focus, or specific files/modules to review"
user-invocable: true
---

## User Input

```text
$ARGUMENTS
```

You **MUST** consider the user input before proceeding (if not empty).

## Task

Run a comprehensive architecture review of the current project across **22 criteria**, using **17 parallel agents**. Each agent writes results to a separate .md file.

### Step 1: Preparation

1. Read CLAUDE.md or README to understand language, frameworks, project structure.
2. Create `.review/` folder in project root (if it doesn't exist): `mkdir -p .review`

### Step 2: Launch 17 agents IN PARALLEL

**CRITICAL rules:**
- Do NOT use `subagent_type: "Explore"` — Explore agents cannot write files. Use default (general-purpose) agents.
- All agents: `run_in_background: true`, launched in **one message**.
- Every agent MUST write results to a file via Write tool.
- Do NOT put `[CWD]` in prompts — agents automatically inherit the working directory.

**File format for every agent:**

```markdown
# [Criterion Name]

**Score: X/10**

## Key Findings
- ...

## Details
...
```

---

#### Agent 1-6 (combined): Classic Criteria

```
You are 6 experts in one. Analyze the current project across 6 criteria. Read ALL source files.

For each criterion — score 1-10 and summary (3-5 lines):
1. Architecture — modularity, patterns, coupling, extensibility
2. Complexity — cyclomatic, cognitive, nesting, function length
3. DRY — code duplication, repeating patterns
4. KISS — simplicity, over-engineering, magic values
5. SOLID — S/O/L/I/D individually
6. Clean Architecture — layers, dependencies, framework independence

MUST write results to .review/01-classic.md via Write tool.
Format: heading, score X/10 per criterion, summary. In Russian.
```

#### Agent 7: No Hardcoded Configuration

```
Find ALL hardcoded values in the current project: strings, numbers, URLs, timeouts, limits, defaults without override, strings without i18n. For each — file:line. Score 1-10.

MUST write results to .review/07-hardcoded-config.md via Write tool.
In Russian, compact.
```

#### Agent 8: NASA Principles (JPL Power of 10)

```
Evaluate the current project against NASA's 10 rules: simple control flow, loop bounds, no dynamic memory after init, functions <60 lines, assertions, minimal scope, check return values, minimal magic/eval, minimal mutable globals, strict type checking.

MUST write results to .review/08-nasa.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 9: Self-Documenting Code

```
Evaluate the current project: variable/function names, are comments needed, WTF moments, file structure, docstrings, type hints, code smells.

MUST write results to .review/09-self-documenting.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 10: Mathematical Coverage

```
Evaluate the current project — coverage of domains and ranges: are all input values handled? (None, empty string, negative, boundary). Completeness of if-elif branches. Invariants.

MUST write results to .review/10-math-coverage.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 11: Gamedev Perspective (Full Connectivity)

```
Evaluate the current project from a gamedev developer's perspective: where does SOLID create unnecessary layers? Where is full connectivity simpler? Cross-cutting concerns? Easy to "just call the function"? Balance of practicality vs elegance.

MUST write results to .review/11-gamedev.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 12: Big-O Complexity

```
For the current project — O() complexity of key functions. Find hidden O(n^2), unnecessary passes, O(n) instead of O(1). Scalability. Table of critical functions.

MUST write results to .review/12-big-o.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 13: Memory Optimization

```
Analyze the current project. Be picky about allocations, wary of caches. Find: unnecessary allocations, leaks, growing structures without cleanup, global objects without release, lifecycle problems.

MUST write results to .review/13-memory.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 14: Execution Efficiency

```
Analyze the current project. Find wasted work: code with unused results, repeated computations, unnecessary async, per-call checks, unnecessary I/O, import-time side effects.

MUST write results to .review/14-execution.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 15: Business-Level ROI

```
Analyze the current project. How much code -> useful for the product? % business logic vs infrastructure. Bloated modules for small tasks. Could it be 2x smaller? Lines-to-features ratio.

MUST write results to .review/15-business-roi.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 16: Reflector ("is this code doing nonsense")

```
Analyze the current project. For each module: "is this doing nonsense?" Abstractions for abstractions' sake? Dead code? 50 lines for a 5-line task? Defensive programming to absurdity? Be maximally honest.

MUST write results to .review/16-bullshit-detector.md via Write tool.
Score 1-10. In Russian.
```

#### Agent 17: Fail Fast

```
Analyze the current project. Fail fast principles: time bombs, silent except pass, missing startup validation, no strict/mypy, no assertions, state corruption without detection.

MUST write results to .review/17-fail-fast.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 18: WYSIWYG Code

```
Analyze the current project. Code should look like what it does. Find: function X does Y, ignored parameters, non-obvious side effects, lambdas in data, reflection instead of explicit calls.

MUST write results to .review/18-wysiwyg.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 19: Idempotent State Flow

```
Analyze the current project. Evaluate: cumulative mutations (append/+=) instead of replacement, double-click safety, explicit FSM or implicit, bijective correspondence, immutability, state recovery.

MUST write results to .review/19-idempotent-state.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 20: Essential vs Accidental Complexity (McConnell/Brooks)

```
Analyze the current project. Classify ALL significant complexity using the McConnell/Brooks framework:

1. Essential complexity — inherent to the problem domain. What MUST be complex because the real world demands it? Business rules, protocol requirements, domain model intricacies. This complexity cannot be eliminated, only managed.

2. Accidental complexity — self-inflicted by tools, architecture, or decisions. Over-engineered build systems, unnecessary abstractions, framework workarounds, language limitation hacks, historical debt, tooling ceremony.

For each major module/subsystem:
- Classify its complexity as essential or accidental with approximate ratio
- For accidental: could it be eliminated? What caused it?
- For essential: is it well-managed or does it leak into unrelated code?

Key questions:
- Is the project fighting accidental complexity or creating more of it?
- What % of developer effort goes to essential vs accidental problems?
- Are there modules where accidental complexity exceeds essential?

MUST write results to .review/20-essential-accidental.md via Write tool.
Score 1-10 (10 = minimal accidental complexity, essential complexity well-managed). In Russian, compact.
```

#### Agent 21: Information Hiding (Parnas)

```
Analyze the current project. Evaluate information hiding quality (Parnas' principle — each module hides a "secret"):

1. Module secrets — does each module/class hide its implementation details? (data structures, algorithms, file formats, network protocols, hardware specifics)
2. Interface narrowness — are public APIs minimal and focused, or do they expose internal state and implementation choices?
3. Change propagation — if an implementation detail changes in module A, how many other modules must change? Map the blast radius of likely changes.
4. Leaky abstractions — where do implementation details bleed through interfaces? (exposing internal types, raw SQL in business logic, platform-specific code in generic modules)
5. Global/shared mutable state — shared state that violates encapsulation boundaries and creates hidden coupling.

For each major module: what is its "secret" (the design decision it should hide)? Does it hide it well or does it leak?

MUST write results to .review/21-information-hiding.md via Write tool.
Score 1-10. In Russian, compact.
```

#### Agent 22: Cognitive Load & Decomposition Quality

```
Analyze the current project. Evaluate cognitive load and decomposition quality using McConnell's "mental juggling objects" framework:

1. Mental objects per function — how many concepts must a developer hold in mind simultaneously? (active variables, state transitions, side effects, preconditions, implicit dependencies, type relationships). Healthy threshold: <=7 per function.
2. Subsystem independence — can you understand subsystem A without knowing internals of subsystem B? Or do you need full system context for any change?
3. Hierarchy clarity — are abstraction levels clearly defined? Can you navigate from high-level architecture to implementation details logically? Are there "level violations" (high-level code mixed with low-level details)?
4. Convention consistency — do naming patterns, code style, structural patterns follow consistent conventions across the codebase? Inconsistency forces the brain to re-learn patterns.
5. Entry point comprehensibility — starting from main entry points (main(), App, routes), how many "mental juggling objects" are needed to trace a typical user flow?

For critical functions/classes: count approximate "mental objects" required. Flag anything exceeding 7. Identify the worst "brain overload" spots in the codebase.

MUST write results to .review/22-cognitive-load.md via Write tool.
Score 1-10. In Russian, compact.
```

### Step 3: Wait and read .review/*.md

After all agents complete:
1. Read all files from `.review/` via `Glob(".review/*.md")` + `Read`
2. Extract scores from each file
3. Compile summary report

### Step 4: Summary Report

Write summary to `.review/SUMMARY.md` AND display to user:

```markdown
# Architecture Review [Project Name] — 22 Criteria

## Summary Table

| # | Criterion | Score | Key Finding |
|---|-----------|-------|-------------|
| 1 | Architecture | X/10 | ... |
| 2 | Complexity | X/10 | ... |
| 3 | DRY | X/10 | ... |
| 4 | KISS | X/10 | ... |
| 5 | SOLID | X/10 | ... |
| 6 | Clean Architecture | X/10 | ... |
| 7 | Hardcoded Config | X/10 | ... |
| 8 | NASA Principles | X/10 | ... |
| 9 | Self-Documenting | X/10 | ... |
| 10 | Math Coverage | X/10 | ... |
| 11 | Gamedev Perspective | X/10 | ... |
| 12 | Big-O | X/10 | ... |
| 13 | Memory | X/10 | ... |
| 14 | Execution Efficiency | X/10 | ... |
| 15 | Business ROI | X/10 | ... |
| 16 | Reflector | X/10 | ... |
| 17 | Fail Fast | X/10 | ... |
| 18 | WYSIWYG | X/10 | ... |
| 19 | Idempotent State | X/10 | ... |
| 20 | Essential vs Accidental | X/10 | ... |
| 21 | Information Hiding | X/10 | ... |
| 22 | Cognitive Load | X/10 | ... |

**Average: X/10**

## Top-5 Critical Issues
1. ...

## Top-5 Strengths
1. ...

## Detailed Reports
Files in `.review/`:
- 01-classic.md (criteria 1-6)
- 07-hardcoded-config.md
- 08-nasa.md
- ...
```

### Important Notes

- 17 agents launch IN PARALLEL in one message — do NOT use `subagent_type: "Explore"` (it cannot write files)
- Every agent MUST write results to `.review/XX-name.md` via Write tool
- Summary report goes to `.review/SUMMARY.md`
- `.review/` should be added to .gitignore
- If an agent didn't write a file — mark as "incomplete" in summary and note the issue
