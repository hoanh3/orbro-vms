# AI Retrospective

## What AI Supported Effectively

**Architecture and Design:** AI was most effective as a design sounding board. When asked about the latency push architecture, it analyzed the codebase, identified three approaches, and recommended WebSocket-native push (bypass Kafka) as most appropriate for high-frequency metrics. This led to a cleaner design than the original Kafka-only path.

**Code Generation:** AI correctly generated DTOs with `@Builder` and factory methods, WebSocket handler methods, scheduler updates, and repository queries. The `ConcurrentHashMap.compute()` atomic swap and Spring `@Transactional` annotation were applied correctly on the first attempt.

**Docker Infrastructure:** AI scaffolded the Docker Compose file with 6 services, health checks, dependency ordering, and environment variable injection — significantly faster than building from scratch.

**Documentation:** AI produced detailed technical documentation with ASCII flow diagrams and property name mappings for the architecture report.

## Key Takeaways

Roughly 20–30% of the AI-generated code needed manual correction. Not ideal, but not a disaster either — the key is knowing where to look.

AI was most reliable on tasks that are structurally complex but pattern-driven: DTOs, WebSocket handlers, Docker Compose. Least reliable on anything environment-specific: Alpine packages, Docker DNS, property binding conventions.

The most practical lesson: read every modified file in full before using it. Not because AI is careless — but because it doesn't know your codebase the way you do, and the details that break things (a property name, a network address) are exactly the ones that don't show up in any pattern.