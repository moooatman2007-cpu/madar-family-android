#!/usr/bin/env python3
"""Fetch both registered Firebase Android app configs using the authenticated gcloud session."""
from __future__ import annotations

import base64
import json
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

PROJECT_ID = "modar-f206f"
EXPECTED_PACKAGES = {
    "com.aistudio.studentmanager.xpseeg",
    "com.aistudio.madarfamily.xqrmkp",
}
API_ROOT = "https://firebase.googleapis.com/v1beta1"


def get_access_token() -> str:
    try:
        token = subprocess.check_output(
            ["gcloud", "auth", "print-access-token"],
            text=True,
            stderr=subprocess.DEVNULL,
            timeout=30,
        ).strip()
    except (subprocess.CalledProcessError, FileNotFoundError, subprocess.TimeoutExpired):
        raise SystemExit("Google service-account authentication did not produce an access token.")
    if not token:
        raise SystemExit("Google service-account authentication returned an empty access token.")
    return token


def get_json(url: str, token: str) -> dict:
    request = urllib.request.Request(
        url,
        headers={"Authorization": f"Bearer {token}", "Accept": "application/json"},
    )
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            payload = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        # Do not print the response body: API errors can contain project/account details.
        raise SystemExit(f"Firebase Management API request failed (HTTP {error.code}).")
    except (urllib.error.URLError, TimeoutError, UnicodeDecodeError, json.JSONDecodeError):
        raise SystemExit("Firebase Management API could not be reached or returned invalid JSON.")
    if not isinstance(payload, dict):
        raise SystemExit("Firebase Management API returned an unexpected response.")
    return payload


def main() -> None:
    token = get_access_token()
    found_apps: dict[str, str] = {}
    page_token: str | None = None

    while True:
        query = {"pageSize": "100"}
        if page_token:
            query["pageToken"] = page_token
        url = f"{API_ROOT}/projects/{PROJECT_ID}/androidApps?{urllib.parse.urlencode(query)}"
        listing = get_json(url, token)
        apps = listing.get("apps", [])
        if isinstance(apps, list):
            for app in apps:
                if not isinstance(app, dict):
                    continue
                package_name = app.get("packageName")
                app_id = app.get("appId")
                if package_name in EXPECTED_PACKAGES and isinstance(app_id, str):
                    found_apps[package_name] = app_id
        page_token = listing.get("nextPageToken")
        if not page_token or EXPECTED_PACKAGES.issubset(found_apps):
            break

    missing = EXPECTED_PACKAGES - found_apps.keys()
    if missing:
        raise SystemExit("Firebase project does not contain both registered Android application IDs.")

    app_configs: list[dict] = []
    for package_name in sorted(EXPECTED_PACKAGES):
        app_id = urllib.parse.quote(found_apps[package_name], safe="")
        url = f"{API_ROOT}/projects/{PROJECT_ID}/androidApps/{app_id}/config"
        result = get_json(url, token)
        encoded_config = result.get("configFileContents")
        if not isinstance(encoded_config, str) or not encoded_config:
            raise SystemExit("Firebase Management API did not return an Android config file.")
        try:
            config_bytes = base64.b64decode(encoded_config, validate=True)
            config = json.loads(config_bytes.decode("utf-8"))
        except (ValueError, UnicodeDecodeError, json.JSONDecodeError):
            raise SystemExit("Firebase Management API returned an invalid Android config file.")
        if not isinstance(config, dict) or not isinstance(config.get("client"), list):
            raise SystemExit("Firebase Android config has an unexpected structure.")
        app_configs.append(config)

    base = app_configs[0]
    merged = dict(base)
    merged["client"] = [
        client
        for config in app_configs
        for client in config.get("client", [])
        if isinstance(client, dict)
    ]
    project_id = merged.get("project_info", {}).get("project_id")
    packages = {
        client.get("client_info", {}).get("android_client_info", {}).get("package_name")
        for client in merged["client"]
    }
    if project_id != PROJECT_ID or not EXPECTED_PACKAGES.issubset(packages):
        raise SystemExit("Combined Firebase config failed project/package validation.")

    output = Path("app/google-services.json")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(merged, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("Generated and validated google-services.json for both Madar Android applications.")


if __name__ == "__main__":
    main()
