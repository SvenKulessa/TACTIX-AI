import os
from pathlib import Path
from fastapi import FastAPI, Response
from backend.tactix_integrations_router import router

app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)
app.include_router(router)

@app.get("/")
@app.get("/health")
@app.get("/healthz")
def health():
    return {"status": "ok", "project": "FC-MOBILE_27"}

@app.get("/readyz")
def ready(response: Response):
    response.status_code = 503
    return {"status": "NOT_PROVEN", "reason": "External dependencies not verified"}

@app.get("/version")
def version():
    return {"project": "FC-MOBILE_27", "sha": os.getenv("RENDER_GIT_COMMIT") or os.getenv("TACTIX_BUILD_SHA") or "NOT_PROVEN"}
