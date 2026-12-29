import os
from playwright.sync_api import Error as PlaywrightError
from playwright.sync_api import sync_playwright
from url_validator import validate_url

def scan_url(url):
    with sync_playwright() as p:
        browser = None

        try:
            proxy_url = os.getenv("ANALYSIS_PROXY_URL")

            if not proxy_url:
                return {
                    "status": "failed",
                    "results": None,
                    "error": "Analysis proxy is not configured"
                }

            validate_url(url)
            browser = p.chromium.launch(
                proxy={"server": proxy_url}
            )

            context = browser.new_context(service_workers="block")
            context.route("**/*", handle_route)

            page = context.new_page()
            response = page.goto(url, timeout=30000)

            if response is None or response.status >= 400:
                status = response.status if response is not None else "unknown"
                return {
                    "status": "failed",
                    "results": None,
                    "error": f"The target website returned an unsuccessful HTTP response: {status}"
                }

            page.add_script_tag(path="node_modules/axe-core/axe.min.js")

            results = page.evaluate("axe.run()")

            return {
                "status": "completed",
                "results": results,
                "error": None
            }

        except ValueError as error:
            return {"status": "failed", "results": None, "error": str(error)}

        except PlaywrightError as error:
            return {"status": "failed", "results": None, "error": str(error)}

        finally:
            if browser is not None:
                browser.close()

def handle_route(route):
    try:
        validate_url(route.request.url)
    except ValueError:
        route.abort()
    else:
        route.continue_()
