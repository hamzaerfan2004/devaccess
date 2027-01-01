import pytest
from url_validator import is_public_ip, validate_url
from types import SimpleNamespace
from unittest.mock import patch
from scanner import handle_route, scan_url

@pytest.mark.parametrize("ip_address", [
    "8.8.8.8",
    "1.1.1.1",
    "2606:4700:4700::1111"
])
def test_public_ip_addresses_are_allowed(ip_address):
    assert is_public_ip(ip_address) is True


@pytest.mark.parametrize("ip_address", [
    "127.0.0.1",
    "192.168.1.1",
    "10.0.0.1",
    "169.254.1.1",
    "172.16.0.1",
    "::1",
    "fc00::1",
    "fe80::1",
    "203.0.113.1"
])
def test_non_public_ip_addresses_are_blocked(ip_address):
    assert is_public_ip(ip_address) is False

@pytest.mark.parametrize("url", [
    "https://example.com",
    "http://example.com",
    "https://example.com/accessibility",
    "https://8.8.8.8"
])
def test_valid_public_urls_are_accepted(url, monkeypatch):
    assert validate_url(url) is True


@pytest.mark.parametrize("url", [
    "ftp://example.com",
    "file:///etc/passwd",
    "localhost",
    "http://localhost",
    "http://127.0.0.1",
    "http://192.168.1.1",
    "http://10.0.0.1",
    "http://[::1]",
    "https://",
    "not-a-url",
    "https://user:password@example.com"
])
def test_invalid_or_unsafe_urls_are_rejected(url):
    with pytest.raises(ValueError):
        validate_url(url)

@pytest.mark.parametrize("url", [
    "http://2130706433",
    "http://0x7f000001",
    "http://0177.0.0.1",
    "http://127.1"
])
def test_alternative_loopback_ip_formats_are_rejected(url):
    with pytest.raises(ValueError):
        validate_url(url)

class FakeRoute:
    def __init__(self, url):
        self.request = SimpleNamespace(url=url)
        self.aborted = False
        self.continued = False

    def abort(self):
        self.aborted = True

    def continue_(self):
        self.continued = True

@patch("scanner.validate_url")
def test_safe_browser_request_is_allowed(mock_validate_url):
    route = FakeRoute("https://example.com")

    handle_route(route)

    mock_validate_url.assert_called_once_with("https://example.com")
    assert route.continued is True
    assert route.aborted is False

@patch("scanner.validate_url")
def test_unsafe_browser_request_is_blocked(mock_validate_url):
    mock_validate_url.side_effect = ValueError("Unsafe destination")

    route = FakeRoute("http://192.168.1.1")

    handle_route(route)

    mock_validate_url.assert_called_once_with("http://192.168.1.1")
    assert route.aborted is True
    assert route.continued is False

@patch("scanner.sync_playwright")
@patch("scanner.validate_url")
def test_unsafe_initial_url_is_rejected_before_browser_launch(
    mock_validate_url,
    mock_sync_playwright,
    monkeypatch
):
    monkeypatch.setenv("ANALYSIS_PROXY_URL", "http://172.20.0.2:3128")
    mock_validate_url.side_effect = ValueError(
        "Private or reserved IP addresses are not allowed"
    )

    result = scan_url("http://127.0.0.1")

    assert result["status"] == "failed"
    assert result["results"] is None
    assert result["error"] == "Private or reserved IP addresses are not allowed"

    mock_sync_playwright.return_value.__enter__.return_value.chromium.launch.assert_not_called()

@patch("scanner.sync_playwright")
@patch("scanner.validate_url")
def test_scan_fails_when_proxy_is_not_configured(
    mock_validate_url,
    mock_sync_playwright,
    monkeypatch
):
    monkeypatch.delenv("ANALYSIS_PROXY_URL", raising=False)

    mock_validate_url.return_value = True

    result = scan_url("https://example.com")

    assert result["status"] == "failed"
    assert result["results"] is None
    assert result["error"] == "Analysis proxy is not configured"

    mock_sync_playwright.return_value.__enter__.return_value.chromium.launch.assert_not_called()

@patch("scanner.sync_playwright")
@patch("scanner.validate_url")
def test_scan_uses_configured_proxy(
    mock_validate_url,
    mock_sync_playwright,
    monkeypatch
):
    monkeypatch.setenv(
        "ANALYSIS_PROXY_URL",
        "http://172.20.0.2:3128"
    )

    mock_validate_url.return_value = True

    mock_browser = mock_sync_playwright.return_value.__enter__.return_value.chromium.launch.return_value

    mock_page = mock_browser.new_context.return_value.new_page.return_value
    mock_page.goto.return_value = SimpleNamespace(status=200)
    mock_page.evaluate.return_value = {"violations": []}

    scan_url("https://example.com")

    mock_sync_playwright.return_value.__enter__.return_value.chromium.launch.assert_called_once_with(
        proxy={"server": "http://172.20.0.2:3128"}
    )

@pytest.mark.parametrize("status", [400, 403, 404, 500])
def test_scan_fails_when_target_returns_http_error(status, monkeypatch):
    monkeypatch.setenv("ANALYSIS_PROXY_URL", "http://172.20.0.2:3128")

    with patch("scanner.validate_url"), patch("scanner.sync_playwright") as mock_sync_playwright:
        mock_page = (
            mock_sync_playwright.return_value.__enter__.return_value
            .chromium.launch.return_value.new_context.return_value.new_page.return_value
        )
        mock_page.goto.return_value = SimpleNamespace(status=status)

        result = scan_url("https://example.com")

        assert result["status"] == "failed"
        assert result["results"] is None
        assert str(status) in result["error"]
        mock_page.add_script_tag.assert_not_called()
        mock_page.evaluate.assert_not_called()


def test_scan_fails_when_navigation_returns_no_response(monkeypatch):
    monkeypatch.setenv("ANALYSIS_PROXY_URL", "http://172.20.0.2:3128")

    with patch("scanner.validate_url"), patch("scanner.sync_playwright") as mock_sync_playwright:
        mock_page = (
            mock_sync_playwright.return_value.__enter__.return_value
            .chromium.launch.return_value.new_context.return_value.new_page.return_value
        )
        mock_page.goto.return_value = None

        result = scan_url("https://example.com")

        assert result["status"] == "failed"
        assert result["results"] is None
        assert "unknown" in result["error"]
        mock_page.add_script_tag.assert_not_called()
        mock_page.evaluate.assert_not_called()
