FROM python:3.12-slim
WORKDIR /app
COPY pyproject.toml openapi.yaml ./
COPY app ./app
COPY prompts ./prompts
RUN pip install --no-cache-dir .
# The service does not run as root.
USER nobody
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
