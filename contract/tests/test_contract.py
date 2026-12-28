"""Contract and local mock tests. Run with python3 -m unittest discover -s contract/tests."""

from __future__ import annotations

import http.client
import json
import pathlib
import subprocess
import threading
import unittest
import uuid

ROOT = pathlib.Path(__file__).resolve().parents[2]
CONTRACT = ROOT / "contract" / "openapi.yaml"


def parse_yaml(path: pathlib.Path) -> dict:
    """Parse YAML using Ruby's standard-library YAML parser, without extra packages."""
    source = (
        "require 'yaml'; require 'json'; "
        "puts JSON.generate(YAML.safe_load(File.read(ARGV.fetch(0)), aliases: false))"
    )
    parsed = subprocess.run(
        ["ruby", "-e", source, str(path)],
        check=True,
        capture_output=True,
        text=True,
    )
    return json.loads(parsed.stdout)


def resolve(document: dict, reference: str) -> dict:
    assert reference.startswith("#/"), reference
    node = document
    for segment in reference[2:].split("/"):
        node = node[segment.replace("~1", "/").replace("~0", "~")]
    return node


class OpenApiContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.document = parse_yaml(CONTRACT)
        cls.operation = cls.document["paths"]["/api/v1/emergency-requests"]["post"]

    def test_declares_emergency_reservation_and_jwt_authentication(self) -> None:
        self.assertEqual("3.1.0", self.document["openapi"])
        self.assertIn({"bearerAuth": []}, self.operation["security"])
        self.assertIn("201", self.operation["responses"])
        self.assertIn("200", self.operation["responses"])

    def test_specialties_are_explicit_nhs_reference_values(self) -> None:
        request = resolve(
            self.document,
            self.operation["requestBody"]["content"]["application/json"]["schema"]["$ref"],
        )
        specialty = resolve(self.document, request["properties"]["specialty"]["$ref"])
        self.assertEqual(
            ["CARDIOLOGY", "CLINICAL_IMMUNOLOGY", "DIAGNOSTIC_NEUROPATHOLOGY"],
            specialty["enum"],
        )

    def test_location_is_required_in_body_and_never_in_url_parameters(self) -> None:
        body_schema = resolve(
            self.document,
            self.operation["requestBody"]["content"]["application/json"]["schema"]["$ref"],
        )
        self.assertIn("location", body_schema["required"])
        self.assertIn("location", body_schema["properties"])
        parameters = self.operation.get("parameters", [])
        self.assertFalse(any(param.get("in") in ("path", "query") for param in parameters))

    def test_idempotency_header_and_error_responses_are_defined(self) -> None:
        header = next(
            param
            for param in self.operation["parameters"]
            if param["name"] == "Idempotency-Key"
        )
        self.assertEqual("header", header["in"])
        self.assertTrue(header["required"])
        for status in ("400", "401", "404", "409", "422", "429", "503"):
            self.assertIn(status, self.operation["responses"])
            response = resolve(
                self.document, self.operation["responses"][status]["$ref"]
            )
            self.assertIn("application/problem+json", response["content"])

    def test_all_local_openapi_references_resolve(self) -> None:
        references = []

        def collect(node):
            if isinstance(node, dict):
                if "$ref" in node:
                    references.append(node["$ref"])
                for value in node.values():
                    collect(value)
            elif isinstance(node, list):
                for value in node:
                    collect(value)

        collect(self.document)
        for reference in references:
            with self.subTest(reference=reference):
                resolve(self.document, reference)


class MockApiTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        import sys

        sys.path.insert(0, str(ROOT / "contract"))
        import mock_server

        cls.mock_server = mock_server

    def setUp(self) -> None:
        self.server = self.mock_server.make_server("127.0.0.1", 0)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.host, self.port = self.server.server_address

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)

    def request(self, method: str, path: str, payload=None, headers=None):
        connection = http.client.HTTPConnection(self.host, self.port, timeout=2)
        body = None if payload is None else json.dumps(payload)
        request_headers = dict(headers or {})
        if payload is not None:
            request_headers.setdefault("Content-Type", "application/json")
        connection.request(method, path, body=body, headers=request_headers)
        response = connection.getresponse()
        data = response.read()
        result = (response.status, response.getheaders(), data)
        connection.close()
        return result

    @staticmethod
    def auth(key: str) -> dict:
        return {"Authorization": "Bearer mock-token", "Idempotency-Key": key}

    @staticmethod
    def request_body(specialty="CARDIOLOGY", longitude=-0.1) -> dict:
        return {
            "specialty": specialty,
            "location": {"latitude": 51.5, "longitude": longitude},
        }

    def test_mock_page_and_nearest_hospital_reservation(self) -> None:
        page_status, _, page = self.request("GET", "/")
        self.assertEqual(200, page_status)
        self.assertIn(b"MedHead", page)

        key = str(uuid.uuid4())
        status, headers, raw_body = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(),
            self.auth(key),
        )
        result = json.loads(raw_body)
        self.assertEqual(201, status)
        self.assertEqual("Fred Brooks", result["hospital"]["name"])
        self.assertEqual("CARDIOLOGY", result["specialty"])
        self.assertEqual("false", dict(headers)["Idempotency-Replayed"])

    def test_replay_returns_same_reservation_and_changed_payload_conflicts(self) -> None:
        key = str(uuid.uuid4())
        first = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(),
            self.auth(key),
        )
        replay = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(),
            self.auth(key),
        )
        conflict = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(longitude=-0.2),
            self.auth(key),
        )
        self.assertEqual(201, first[0])
        self.assertEqual(200, replay[0])
        self.assertEqual(json.loads(first[2]), json.loads(replay[2]))
        self.assertEqual("true", dict(replay[1])["Idempotency-Replayed"])
        self.assertEqual(409, conflict[0])
        second_reservation = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(),
            self.auth(str(uuid.uuid4())),
        )
        no_bed = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(),
            self.auth(str(uuid.uuid4())),
        )
        self.assertEqual(201, second_reservation[0])
        self.assertEqual(404, no_bed[0])

    def test_returns_not_found_when_all_matching_beds_are_taken(self) -> None:
        for _ in range(2):
            status, _, _ = self.request(
                "POST",
                "/api/v1/emergency-requests",
                self.request_body(),
                self.auth(str(uuid.uuid4())),
            )
            self.assertEqual(201, status)
        status, _, raw_body = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(),
            self.auth(str(uuid.uuid4())),
        )
        self.assertEqual(404, status)
        self.assertEqual("NO_ELIGIBLE_HOSPITAL", json.loads(raw_body)["code"])

    def test_rejects_missing_authentication_and_unknown_specialty(self) -> None:
        status, _, _ = self.request(
            "POST", "/api/v1/emergency-requests", self.request_body()
        )
        self.assertEqual(401, status)
        status, _, raw_body = self.request(
            "POST",
            "/api/v1/emergency-requests",
            self.request_body(specialty="MADE_UP"),
            self.auth(str(uuid.uuid4())),
        )
        self.assertEqual(422, status)
        self.assertEqual("UNSUPPORTED_SPECIALTY", json.loads(raw_body)["code"])


if __name__ == "__main__":
    unittest.main()
