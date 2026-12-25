"""ASGI entrypoint for uvicorn."""

from chalkmate_gateway.app import create_app

app = create_app()
