
import json
import os
import signal
import subprocess
import sys
import threading
from pathlib import Path


MAX_CONCURRENT_SCANS = max(
    1, int(os.getenv("MAX_CONCURRENT_SCANS", "2"))
)
SCAN_TIMEOUT_SECONDS = max(
    1.0, float(os.getenv("SCAN_TIMEOUT_SECONDS", "60"))
)

_scan_slots = threading.BoundedSemaphore(MAX_CONCURRENT_SCANS)

WORKER_PATH = Path(__file__).resolve().with_name("scan_worker.py")


class ScanCapacityExceeded(Exception):
    pass


class ScanTimedOut(Exception):
    pass


class ScanWorkerError(Exception):
    pass


def terminate_process_tree(process):
    if os.name == "nt":
        if process.poll() is not None:
            return

        try:
            subprocess.run(
                ["taskkill", "/PID", str(process.pid), "/T", "/F"],
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
                check=False,
                timeout=10
            )
        except (OSError, subprocess.TimeoutExpired):
            if process.poll() is None:
                process.kill()

    else:
        try:
            os.killpg(process.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass

    try:
        process.communicate(timeout=5)
    except subprocess.TimeoutExpired:
        if process.poll() is None:
            process.kill()
        process.communicate()


def run_scan(url):
    if not _scan_slots.acquire(blocking=False):
        raise ScanCapacityExceeded(
            "The analysis service is currently at capacity"
        )

    process = None
    timed_out = False

    try:
        process_options = {}

        if os.name == "nt":
            process_options["creationflags"] = (
                subprocess.CREATE_NEW_PROCESS_GROUP
            )
        else:
            process_options["start_new_session"] = True

        process = subprocess.Popen(
            [sys.executable, str(WORKER_PATH)],
            cwd=str(WORKER_PATH.parent),
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            encoding="utf-8",
            **process_options
        )

        try:
            stdout, _ = process.communicate(
                input=json.dumps({"url": url}),
                timeout=SCAN_TIMEOUT_SECONDS
            )
        except subprocess.TimeoutExpired:
            timed_out = True
            raise ScanTimedOut(
                "The scan exceeded its time limit"
            )

        if process.returncode != 0:
            raise ScanWorkerError(
                "The analysis worker exited unexpectedly"
            )

        try:
            result = json.loads(stdout)
        except (json.JSONDecodeError, TypeError):
            raise ScanWorkerError(
                "The analysis worker returned an invalid response"
            )

        if not isinstance(result, dict):
            raise ScanWorkerError(
                "The analysis worker returned an invalid response"
            )

        if result.get("status") == "completed":
            valid_result = (
                isinstance(result.get("results"), dict)
                and result.get("error") is None
            )
        elif result.get("status") == "failed":
            valid_result = (
                result.get("results") is None
                and isinstance(result.get("error"), str)
                and bool(result["error"].strip())
            )
        else:
            valid_result = False

        if not valid_result:
            raise ScanWorkerError(
                "The analysis worker returned an invalid response"
            )

        return result

    except OSError as error:
        raise ScanWorkerError(
            "Unable to start the analysis worker"
        ) from error

    finally:
        try:
            if process is not None:
                if os.name != "nt":
                    terminate_process_tree(process)
                elif timed_out:
                    terminate_process_tree(process)
        finally:
            _scan_slots.release()
