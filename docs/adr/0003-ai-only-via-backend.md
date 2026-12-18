# 0003: The app reaches cloud AI models only through our backend

- Status: Accepted
- Date: 2026-12-18
- Deciders: product owner, A0, A4, A9

## Context

Chalkmate uses large language models to plan lessons and draw on the board. Calling a model
provider directly from the app would put an API key inside the APK, where anyone can extract it
([OWASP MASVS](https://mas.owasp.org/MASVS/) MASVS-STORAGE and MASVS-CRYPTO). It would also tie each
app release to one provider's SDK and prompt format, and leave us no place to enforce per-teacher
quotas, cost caps or safety filters for content shown to children.

## Decision

1. The app never contains a model provider API key or SDK for a cloud model.
2. All cloud model calls go through `backend/agent-gateway`, which owns authentication, per-teacher
   quotas, cost tracking, prompts, the tool registry, safety filters and provider choice.
3. The app talks to the gateway over TLS only, with a short-lived user token kept in encrypted
   storage.
4. In the app, `core:ai` implements the domain interface `AiProvider`. Feature code never knows
   which model or provider is behind it.
5. On-device models (for example Gemini Nano through ML Kit) are allowed in the app, because they
   need no key and no network. They also implement `AiProvider` and live in `core:ai` (ML Kit
   GenAI is the only ML Kit API allowed outside `core:recognition`).
6. Anything returned by the gateway is treated as untrusted input: `core:ai` validates every tool
   call against the schemas in `contracts/` before it becomes a `CanvasOp` (see ADR 0002).

## Consequences

- Keys can be rotated and providers switched without an app update.
- Quotas, cost caps and safety filters apply to every client in one place.
- Every AI feature needs the backend online (except on-device fallbacks). Offline mode must degrade
  gracefully.
- We run and pay for a backend. Its language and hosting are still open decisions (see
  [architecture.md](../architecture.md#open-decisions)).
- A9 reviews every change to prompts, the gateway's auth or the data sent to providers.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Provider SDK in the app with an embedded key | Key extraction is trivial; no quotas or cost control; violates MASVS. |
| Provider SDK in the app with a key fetched at runtime | Still exposes a long-lived key to any user with a proxy; still no central safety filtering. |
| Firebase AI Logic (or similar client SDK with App Check) | Reduces key exposure, but prompts, tool registry and safety logic would live in the app and need an app release to change. Could still be used behind the gateway later. |

## References

- [OWASP MASVS](https://mas.owasp.org/MASVS/)
- [Android: security best practices](https://developer.android.com/privacy-and-security/security-tips)
