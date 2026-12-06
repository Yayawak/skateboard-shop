# 📚 Skateboard Shop — Documentation

> ร้านอุปกรณ์สเกตบอร์ดออนไลน์ (สต็อกเอง) · Java Spring Boot · Thymeleaf + HTMX · PostgreSQL
> เอกสารเขียนเป็นภาษาไทยปนศัพท์เทคนิค · Diagram ทั้งหมดเป็น **Mermaid** (เปิดใน GitHub หรือ VS Code + extension "Markdown Preview Mermaid Support" จะเห็นภาพ)

## เริ่มอ่านตรงไหน

| ถ้าอยาก… | อ่าน |
|---|---|
| เห็นภาพรวมใน 5 นาที | [00 — Overview](00-overview.md) |
| รู้ว่าระบบต้องทำอะไรบ้าง (FR/NFR/Business rules) | [01 — Requirements](01-requirements.md) |
| เข้าใจผู้ใช้แต่ละแบบทำอะไร | [02 — Use Cases](02-use-cases.md) |
| ดูตาราง/ERD/Class diagram | [03 — Domain Model](03-domain-model.md) |
| ดูกฎการเปลี่ยนสถานะ Order/Payment/Shipment | [04 — State Machines](04-state-machines.md) |
| ดู flow สำคัญทีละขั้น (checkout, แย่งชิ้นสุดท้าย, ตรวจสลิป) | [05 — Sequence Diagrams](05-sequence-diagrams.md) |
| ดูสถาปัตยกรรม, โครงโฟลเดอร์, deploy | [06 — Architecture](06-architecture.md) |
| ดูแผนงาน backend ทีละ milestone (checklist) | [07 — Backend Plan](07-backend-plan.md) |
| ดูหน้าตาเว็บ, wireframe, design system | [08 — Frontend Plan](08-frontend-plan.md) |
| ดูว่าต้อง test อะไร | [09 — Testing Strategy](09-testing-strategy.md) |
| อยากรู้ "ทำไมถึงเลือกแบบนี้" | [10 — Decisions (ADR)](10-decisions.md) |
| เพิ่งเริ่ม Spring Boot — ควรเรียนอะไร ลำดับไหน | [11 — Learning Path](11-learning-path.md) |

## Traceability (ตามรอยได้ทุกชั้น)

```mermaid
flowchart LR
    R["Requirement<br/>FR-ORD-03"] --> U["Use Case<br/>UC-08"] --> S["Sequence<br/>05 §2"] --> P["Plan task<br/>M3"] --> T["Test<br/>T-01, T-02, T-03"] --> C["Commit<br/>feat(ordering): FR-ORD-03"]
```

## สำหรับ Claude
ไฟล์ [`../CLAUDE.md`](../CLAUDE.md) คือ "ความจำของโปรเจกต์" — กฎ, convention, สถานะปัจจุบัน — Claude อ่านทุกครั้งที่เริ่มทำงานใน repo นี้
