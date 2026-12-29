import os
import sys
import threading
import time

import pytest

import scan_runner


def test_scan_capacity_rejects_additional_scans():
    slots = scan_runner._scan_slots
    acquired = []

    try:
        for _ in range(scan_runner.MAX_CONCURRENT_SCANS):
            acquired.append(slots.acquire(blocking=False))

        assert all(acquired)
        assert slots.acquire(blocking=False) is False

    finally:
        for _ in acquired:
            slots.release()



def test_timed_out_worker_is_terminated_and_slot_released(
    tmp_path, monkeypatch
):
    worker = tmp_path / "hanging_worker.py"
    worker.write_text(
        "import time\n"
        "time.sleep(30)\n",
        encoding="utf-8"
    )

    monkeypatch.setattr(scan_runner, "WORKER_PATH", worker)
    monkeypatch.setattr(scan_runner, "SCAN_TIMEOUT_SECONDS", 1)

    original_popen = scan_runner.subprocess.Popen
    worker_processes = []

    def tracking_popen(*args, **kwargs):
        process = original_popen(*args, **kwargs)

        if str(args[0][1]) == str(worker):
            worker_processes.append(process)

        return process

    monkeypatch.setattr(
        scan_runner.subprocess, "Popen", tracking_popen
    )

    with pytest.raises(scan_runner.ScanTimedOut):
        scan_runner.run_scan("https://example.com")

    assert len(worker_processes) == 1
    assert worker_processes[0].poll() is not None

    assert scan_runner._scan_slots.acquire(blocking=False)
    scan_runner._scan_slots.release()


def test_successful_worker_returns_result_and_releases_slot(
    tmp_path, monkeypatch
):
    worker = tmp_path / "successful_worker.py"
    worker.write_text(
        "import json\n"
        "print(json.dumps({"
        "'status': 'completed', "
        "'results': {'violations': []}, "
        "'error': None"
        "}))\n",
        encoding="utf-8"
    )

    monkeypatch.setattr(scan_runner, "WORKER_PATH", worker)

    result = scan_runner.run_scan("https://example.com")

    assert result == {
        "status": "completed",
        "results": {"violations": []},
        "error": None
    }

    assert scan_runner._scan_slots.acquire(blocking=False)
    scan_runner._scan_slots.release()


def test_invalid_worker_response_is_rejected(tmp_path, monkeypatch):
    worker = tmp_path / "invalid_worker.py"
    worker.write_text(
        "print('{\"status\": \"unexpected\"}')\n",
        encoding="utf-8"
    )

    monkeypatch.setattr(scan_runner, "WORKER_PATH", worker)

    with pytest.raises(scan_runner.ScanWorkerError):
        scan_runner.run_scan("https://example.com")

    assert scan_runner._scan_slots.acquire(blocking=False)
    scan_runner._scan_slots.release()

@pytest.mark.skipif(os.name == "nt", reason="Linux process-group test")
def test_timeout_terminates_worker_descendants(tmp_path, monkeypatch):
    worker = tmp_path / "parent_worker.py"
    marker = tmp_path / "child_survived.txt"

    worker.write_text(
        "import subprocess, sys, time\n"
        f"marker = {str(marker)!r}\n"
        "subprocess.Popen([\n"
        "    sys.executable, '-c',\n"
        "    'import time; from pathlib import Path; '\n"
        "    'time.sleep(3); Path(' + repr(marker) + ').write_text(\"alive\")'\n"
        "])\n"
        "time.sleep(30)\n",
        encoding="utf-8"
    )

    monkeypatch.setattr(scan_runner, "WORKER_PATH", worker)
    monkeypatch.setattr(scan_runner, "SCAN_TIMEOUT_SECONDS", 1)

    with pytest.raises(scan_runner.ScanTimedOut):
        scan_runner.run_scan("https://example.com")

    time.sleep(3.5)

    assert not marker.exists()

@pytest.mark.skipif(os.name == "nt", reason="Linux process-group test")
def test_normal_worker_exit_does_not_leave_child_process(
    tmp_path, monkeypatch
):
    worker = tmp_path / "parent_worker.py"
    marker = tmp_path / "child_survived.txt"

    child_code = (
        "import time\n"
        "from pathlib import Path\n"
        "time.sleep(3)\n"
        f"Path({str(marker)!r}).write_text('alive')\n"
    )


    worker.write_text(
        "import subprocess, sys\n"
        f"subprocess.Popen([sys.executable, '-c', {child_code!r}], "
        "stdin=subprocess.DEVNULL, "
        "stdout=subprocess.DEVNULL, "
        "stderr=subprocess.DEVNULL)\n"
        "print('{\"status\":\"completed\","
        "\"results\":{\"violations\":[]},\"error\":null}')\n",
        encoding="utf-8"
    )


    monkeypatch.setattr(scan_runner, "WORKER_PATH", worker)

    result = scan_runner.run_scan("https://example.com")

    assert result["status"] == "completed"

    time.sleep(3.5)

    assert not marker.exists()
