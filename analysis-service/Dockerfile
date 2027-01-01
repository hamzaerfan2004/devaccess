FROM node:22-bookworm-slim AS axe-builder

WORKDIR /axe

COPY package.json package-lock.json ./

RUN npm ci --omit=dev

FROM python:3.11-slim

WORKDIR /app

COPY requirements.txt .

RUN pip install --no-cache-dir --default-timeout=300 --retries=10 -r requirements.txt

ENV PLAYWRIGHT_BROWSERS_PATH=/ms-playwright

RUN playwright install --with-deps chromium \
    && chmod -R a+rX /ms-playwright

COPY --from=axe-builder /axe/node_modules/axe-core /app/node_modules/axe-core

COPY . .

RUN groupadd --system appuser \
    && useradd --system --gid appuser --create-home appuser

USER appuser

CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000", "--no-access-log"]