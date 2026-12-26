# Examples

Examples are outside the starter contract. They exist to show how to add optional integrations without forcing those choices onto every service.

The container examples are self-contained:
- its own Gradle build
- its own distroless Java Dockerfile and Docker Compose stack
- its own `.env.example`
- its own README

Current examples:
- `kafka-basic`: minimal HTTP producer and Kafka consumer flow
- `kafka-streams`: stream joins, enrichment, aggregation, and alerting
- `binance-websocket`: websocket ingestion into Kafka
- `ai-mcp`: shared customer service exposed through REST, read-only MCP, and optional Ollama summaries

The [AI comparison](quarkus-ai/README.md) generates Spring AI and Quarkus
LangChain4j services and runs both against the same local Ollama model and orders.
