FROM python:3.12-slim

WORKDIR /app

COPY --from=ghcr.io/astral-sh/uv:0.11.14 /uv /usr/local/bin/uv

COPY contracts/agent-tools.schema.json /app/contracts/agent-tools.schema.json
COPY backend/tools /app/backend/tools
COPY backend/agent-gateway/pyproject.toml /app/backend/agent-gateway/pyproject.toml
COPY backend/agent-gateway/uv.lock /app/backend/agent-gateway/uv.lock
COPY backend/agent-gateway/src /app/backend/agent-gateway/src

WORKDIR /app/backend/agent-gateway
RUN uv sync --frozen --no-dev --no-editable \
    && useradd --create-home --shell /usr/sbin/nologin appuser \
    && mkdir -p /data \
    && chown -R appuser:appuser /app /data

ENV PATH="/app/backend/agent-gateway/.venv/bin:$PATH" \
    CONTRACT_SCHEMA_PATH="/app/contracts/agent-tools.schema.json" \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

USER appuser
EXPOSE 8080

CMD ["uvicorn", "chalkmate_gateway.main:app", "--host", "0.0.0.0", "--port", "8080"]
