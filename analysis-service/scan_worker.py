
import json
import sys
import traceback

from scanner import scan_url


def failure_result():
    return {
        "status": "failed",
        "results": None,
        "error": "The analysis worker failed"
    }


def is_valid_result(result):
    if not isinstance(result, dict):
        return False

    if result.get("status") == "completed":
        return (
            isinstance(result.get("results"), dict)
            and result.get("error") is None
        )

    if result.get("status") == "failed":
        return (
            result.get("results") is None
            and isinstance(result.get("error"), str)
            and bool(result["error"].strip())
        )

    return False


def main():
    try:
        request = json.load(sys.stdin)

        if not isinstance(request, dict):
            raise ValueError("Invalid scan request")

        url = request.get("url")

        if not isinstance(url, str) or not url.strip():
            raise ValueError("Invalid scan URL")

        result = scan_url(url)

        if not is_valid_result(result):
            raise ValueError("Invalid scanner response")

        # Ensure the result can actually be serialized as JSON.
        json.dumps(result)

    except Exception:
        traceback.print_exc(file=sys.stderr)
        result = failure_result()

    json.dump(result, sys.stdout)
    sys.stdout.flush()


if __name__ == "__main__":
    main()
