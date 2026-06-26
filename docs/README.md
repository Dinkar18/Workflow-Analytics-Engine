# WAE Documentation

## Structure

```
docs/
├── BRD.md                          # Business Requirement Document
├── HLD.md                          # High Level Design
├── LLD.md                          # Low Level Design
├── README.md                       # This file
└── diagrams/
    ├── erd.puml                    # Entity Relationship Diagram
    ├── architecture.puml           # System Architecture
    ├── sequence-auth.puml          # Auth flow (signup/login)
    ├── sequence-execution.puml     # Execution + retry + circuit breaker
    └── sequence-dashboard.puml     # Dashboard + caching flow
```

## Rendering Diagrams to PNG

### Option 1: PlantUML CLI
```bash
# Install
brew install plantuml

# Render all diagrams
plantuml docs/diagrams/*.puml

# Output: .png files alongside .puml files
```

### Option 2: VS Code Extension
Install "PlantUML" extension (jebbs.plantuml), then:
- Open any `.puml` file
- Press `Alt+D` to preview
- Right-click → "Export Current Diagram" for PNG

### Option 3: Online
Paste `.puml` content into https://www.plantuml.com/plantuml/uml

## Reading Order

1. **BRD.md** — What are we building and why?
2. **HLD.md** — How is it structured at a high level?
3. **LLD.md** — How does each piece work internally?
4. **Diagrams** — Visual reference while implementing
