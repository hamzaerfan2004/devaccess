from fastapi import FastAPI, HTTPException

from scan_request import ScanRequest
from scan_runner import (
    run_scan,
    ScanCapacityExceeded,
    ScanTimedOut,
    ScanWorkerError
)
from transformer import transform_axe

app = FastAPI()


@app.get("/health")
def health_check():
    return {"status": "analysis service is running"}


@app.post("/scan")
def create_scan(request: ScanRequest):
    try:
        scan_result = run_scan(request.url)

    except ScanCapacityExceeded as error:
        raise HTTPException(status_code=503, detail=str(error))

    except ScanTimedOut as error:
        raise HTTPException(status_code=504, detail=str(error))

    except ScanWorkerError:
        raise HTTPException(
            status_code=502,
            detail="The analysis worker failed"
        )

    if scan_result["status"] == "completed":
        transform_result = transform_axe(scan_result["results"])

        return {
            "status": "completed",
            "results": transform_result,
            "error": None
        }

    raise HTTPException(
        status_code=422,
        detail=scan_result.get("error", "The scan failed")
    )