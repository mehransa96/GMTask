"""Reject tracked private credential file types even if git add -f bypasses .gitignore."""
import pathlib
import subprocess
import sys

PRIVATE_SUFFIXES = {".jks", ".keystore", ".p12", ".pfx", ".pem", ".key"}
PRIVATE_NAMES = {
    "release-signing.properties",
    "keystore.properties",
    "google-services.json",
    "firebase-config.json",
    "credentials.json",
}

def forbidden(path: str) -> bool:
    p = pathlib.PurePosixPath(path.lower())
    return (
        p.suffix in PRIVATE_SUFFIXES
        or p.name in PRIVATE_NAMES
        or (p.name == ".env" or (p.name.startswith(".env.") and p.name != ".env.example"))
        or (p.name.startswith("service-account") and p.suffix == ".json")
        or p.parts[:2] == ("app", "signing")
    )

if __name__ == "__main__":
    paths = subprocess.check_output(["git", "ls-files", "-z"]).decode("utf-8", "surrogateescape").split("\0")
    blocked = [p for p in paths if p and forbidden(p)]
    if blocked:
        for p in blocked:
            print(f"Forbidden credential path: {p!r}", file=sys.stderr)
        sys.exit(1)
    print("No tracked private credential paths.")
