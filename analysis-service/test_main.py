from fastapi.testclient import TestClient
from main import app
from unittest.mock import patch

client = TestClient(app)

def test_health_check():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {
        "status": "analysis service is running"
    }

@patch("main.run_scan")
def test_create_scan(mock_run_scan):
    mock_run_scan.return_value = {
        "status": "completed",
        "results": {
            "passes": [],
            "violations": [],
            "incomplete": []
        },
        "error": None
    }

    response = client.post(
        "/scan",
        json={"url": "https://example.com"}
    )

    assert response.status_code == 200

    assert response.json() == {
        "status": "completed",
        "results": {
            "passes": [],
            "violations": [],
            "incomplete": []
        },
        "error": None
    }

@patch("main.run_scan")
def test_create_scan_failure(mock_run_scan):
    mock_run_scan.return_value = {
        "status": "failed",
        "results": None,
        "error": "Page.goto: net::ERR_CONNECTION_TIMED_OUT"
    }

    response = client.post(
        "/scan",
        json={"url": "https://10.255.255.1"}
    )

    assert response.status_code == 422
    assert response.json() == {
        "detail": "Page.goto: net::ERR_CONNECTION_TIMED_OUT"
    }

def test_create_scan_rejects_empty_url():
    response = client.post(
        "/scan",
        json={"url": ""}
    )

    assert response.status_code == 422


def test_create_scan_rejects_url_exceeding_maximum_length():
    response = client.post(
        "/scan",
        json={"url": "https://" + "a" * 2048}
    )

    assert response.status_code == 422


def test_create_scan_rejects_whitespace_only_url():
    response = client.post(
        "/scan",
        json={"url": "   "}
    )

    assert response.status_code == 422

from scan_runner import (
    ScanCapacityExceeded,
    ScanTimedOut,
    ScanWorkerError
)


@patch("main.run_scan", side_effect=ScanCapacityExceeded("Service at capacity"))
def test_create_scan_capacity_exceeded(mock_run_scan):
    response = client.post(
        "/scan",
        json={"url": "https://example.com"}
    )

    assert response.status_code == 503
    assert response.json() == {"detail": "Service at capacity"}


@patch("main.run_scan", side_effect=ScanTimedOut("Scan timed out"))
def test_create_scan_timeout(mock_run_scan):
    response = client.post(
        "/scan",
        json={"url": "https://example.com"}
    )

    assert response.status_code == 504
    assert response.json() == {"detail": "Scan timed out"}


@patch("main.run_scan", side_effect=ScanWorkerError("Internal worker detail"))
def test_create_scan_worker_error(mock_run_scan):
    response = client.post(
        "/scan",
        json={"url": "https://example.com"}
    )

    assert response.status_code == 502
    assert response.json() == {
        "detail": "The analysis worker failed"
    }