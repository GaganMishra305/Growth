# Architecture & Design Decisions

| Decision ID | Area | Choice | Rationale |
| ----------- | ---- | ------ | --------- |
| D-001 | Platform / Build | AGP 8.7.2, Kotlin 2.0.21, KSP 2.0.21-1.0.28 | Modern stable toolchain matching spec Section 2. |
| D-002 | Theme & Style | Pure Dark theme (`#0D1117`), Blue heatmap scale | GitHub dark aesthetic as defined in spec Section 1 & 6. |
| D-003 | Database Architecture | Room with pre-packaged schema export in `app/schemas` | Ensures schema verification and safe migration path. |
