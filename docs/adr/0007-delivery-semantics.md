# ADR 0007: Measurable delivery semantics

TaskForge keeps at-least-once execution as the honest contract. Stable step-run operation keys are sent in standard and TaskForge-specific headers. Inbound messages are durably deduplicated by project/source/message ID. External operations may be `AMBIGUOUS`; only target callbacks/query evidence or an audited operator decision may resolve them. Dedup records have an independently configured retention horizon and cannot be cleaned while an associated operation is unresolved. See the formal [guarantee matrix](../delivery-guarantees.md).
