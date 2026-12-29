
import socket
from ipaddress import ip_address
from urllib.parse import urlsplit


def is_public_ip(value):
    try:
        address = ip_address(value)
    except ValueError:
        return False

    return address.is_global and not address.is_multicast


def validate_url(url):
    try:
        parsed_url = urlsplit(url)

        if parsed_url.scheme not in ("http", "https"):
            raise ValueError("Only HTTP and HTTPS URLs are allowed")

        if not parsed_url.hostname:
            raise ValueError("URL must contain a hostname")

        if parsed_url.username or parsed_url.password:
            raise ValueError("URLs containing credentials are not allowed")

        # Validate the port, including its permitted range.
        port = parsed_url.port

        hostname = parsed_url.hostname.lower().rstrip(".")

        if hostname == "localhost" or hostname.endswith(".localhost"):
            raise ValueError("Localhost URLs are not allowed")

        try:
            ip_address(hostname)
            is_ip_address = True
        except ValueError:
            try:
                hostname = socket.inet_ntoa(socket.inet_aton(hostname))
                is_ip_address = True
            except OSError:
                is_ip_address = False

        if is_ip_address and not is_public_ip(hostname):
            raise ValueError(
                "Private or reserved IP addresses are not allowed"
            )

        return True

    except ValueError as error:
        raise ValueError(str(error)) from error
