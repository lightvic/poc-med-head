"""Local-only, in-memory mock for the MedHead OpenAPI contract."""

from __future__ import annotations

import argparse
import hashlib
import json
import math
import threading
import uuid
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

API_PATH = "/api/v1/emergency-requests"
MOCK_TOKEN = "mock-token"
MAX_BODY_BYTES = 8192
SPECIALTIES = {
    "CARDIOLOGY",
    "CLINICAL_IMMUNOLOGY",
    "DIAGNOSTIC_NEUROPATHOLOGY",
}
CONTRACT_PATH = Path(__file__).with_name("openapi.yaml")

INDEX_HTML = """<!doctype html>
<html lang="fr">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Mock MedHead — demande d'urgence</title>
  <style>
    body { font: 16px/1.5 system-ui, sans-serif; max-width: 760px; margin: 3rem auto; padding: 0 1rem; color: #18212b; }
    label { display: block; margin: 1rem 0 .25rem; font-weight: 650; }
    input, select, button { font: inherit; padding: .55rem; }
    input, select { width: 100%; box-sizing: border-box; }
    button { margin: 1rem .5rem 0 0; cursor: pointer; }
    code, pre { background: #f1f4f7; border-radius: 4px; padding: .2rem .35rem; }
    pre { padding: 1rem; overflow: auto; min-height: 5rem; }
    .note { border-left: 4px solid #146b55; padding: .7rem 1rem; background: #f0f8f5; }
  </style>
</head>
<body>
  <h1>Mock MedHead</h1>
  <p>Envoyez une demande fictive et observez la réservation et les réponses d'idempotence.</p>
  <p class="note">Serveur de développement local uniquement. Jeton de démonstration : <code>mock-token</code>. Les données et coordonnées d'hôpitaux sont fictives.</p>
  <form id="request-form">
    <label for="specialty">Spécialité NHS</label>
    <select id="specialty">
      <option value="CARDIOLOGY">Cardiology</option>
      <option value="CLINICAL_IMMUNOLOGY">Clinical Immunology</option>
      <option value="DIAGNOSTIC_NEUROPATHOLOGY">Diagnostic Neuropathology</option>
    </select>
    <label for="latitude">Latitude</label>
    <input id="latitude" type="number" min="-90" max="90" step="any" value="51.5" required>
    <label for="longitude">Longitude</label>
    <input id="longitude" type="number" min="-180" max="180" step="any" value="-0.1" required>
    <label for="idempotency-key">Clé d'idempotence</label>
    <input id="idempotency-key" autocomplete="off" required>
    <button type="submit">Envoyer la demande</button>
    <button id="new-key" type="button">Nouvelle clé</button>
  </form>
  <h2>Réponse HTTP</h2>
  <pre id="response" aria-live="polite">Aucune demande envoyée.</pre>
  <p><a href="/openapi.yaml">Ouvrir le contrat OpenAPI</a></p>
  <script>
    const keyField = document.querySelector('#idempotency-key');
    const newKey = () => keyField.value = crypto.randomUUID();
    newKey();
    document.querySelector('#new-key').addEventListener('click', newKey);
    document.querySelector('#request-form').addEventListener('submit', async (event) => {
      event.preventDefault();
      const payload = {
        specialty: document.querySelector('#specialty').value,
        location: {
          latitude: Number(document.querySelector('#latitude').value),
          longitude: Number(document.querySelector('#longitude').value)
        }
      };
      const response = await fetch('/api/v1/emergency-requests', {
        method: 'POST',
        headers: {
          'Authorization': 'Bearer mock-token',
          'Content-Type': 'application/json',
          'Idempotency-Key': keyField.value
        },
        body: JSON.stringify(payload)
      });
      const data = await response.json();
      document.querySelector('#response').textContent =
        `HTTP ${response.status}\\nIdempotency-Replayed: ${response.headers.get('Idempotency-Replayed') || 'false'}\\n\\n` +
        JSON.stringify(data, null, 2);
    });
  </script>
</body>
</html>
"""


class MockService:
    """Stateful fixture that simulates atomic bed reservations for local demos."""

    def __init__(self) -> None:
        self.hospitals = [
            {
                "id": "fred-brooks",
                "name": "Fred Brooks",
                "latitude": 51.5,
                "longitude": -0.1,
                "available_beds": 2,
                "specialties": {"CARDIOLOGY", "CLINICAL_IMMUNOLOGY"},
            },
            {
                "id": "julia-crusher",
                "name": "Julia Crusher",
                "latitude": 51.6,
                "longitude": -0.1,
                "available_beds": 0,
                "specialties": {"CARDIOLOGY"},
            },
            {
                "id": "beverly-bashir",
                "name": "Beverly Bashir",
                "latitude": 51.7,
                "longitude": -0.1,
                "available_beds": 5,
                "specialties": {"CLINICAL_IMMUNOLOGY", "DIAGNOSTIC_NEUROPATHOLOGY"},
            },
        ]
        self.idempotency = {}
        self.lock = threading.Lock()

    @staticmethod
    def distance_km(latitude_a, longitude_a, latitude_b, longitude_b) -> float:
        """Return the great-circle distance used only by the deterministic mock."""
        radius_km = 6371.0
        latitude_delta = math.radians(latitude_b - latitude_a)
        longitude_delta = math.radians(longitude_b - longitude_a)
        haversine = (
            math.sin(latitude_delta / 2) ** 2
            + math.cos(math.radians(latitude_a))
            * math.cos(math.radians(latitude_b))
            * math.sin(longitude_delta / 2) ** 2
        )
        return radius_km * 2 * math.asin(math.sqrt(haversine))

    def reserve(self, principal, key, payload):
        canonical_body = json.dumps(payload, sort_keys=True, separators=(",", ":"))
        fingerprint = hashlib.sha256(canonical_body.encode("utf-8")).hexdigest()
        scoped_key = (principal, key)
        with self.lock:
            prior = self.idempotency.get(scoped_key)
            if prior:
                if prior["fingerprint"] != fingerprint:
                    return 409, problem(
                        409,
                        "Conflit de clé d'idempotence",
                        "Cette clé est associée à une autre demande.",
                        "IDEMPOTENCY_KEY_REUSED",
                    ), True
                return 200, prior["body"], True

            location = payload["location"]
            eligible = [
                hospital
                for hospital in self.hospitals
                if payload["specialty"] in hospital["specialties"]
                and hospital["available_beds"] > 0
            ]
            if not eligible:
                return 404, problem(
                    404,
                    "Aucun hôpital éligible",
                    "Aucun hôpital ne dispose actuellement d'un lit libre pour cette spécialité.",
                    "NO_ELIGIBLE_HOSPITAL",
                ), False

            nearest = min(
                eligible,
                key=lambda hospital: self.distance_km(
                    location["latitude"],
                    location["longitude"],
                    hospital["latitude"],
                    hospital["longitude"],
                ),
            )
            nearest["available_beds"] -= 1
            response = {
                "reservationId": str(uuid.uuid4()),
                "hospital": {"id": nearest["id"], "name": nearest["name"]},
                "specialty": payload["specialty"],
                "status": "RESERVED",
                "reservedAt": datetime.now(timezone.utc).isoformat(timespec="seconds").replace(
                    "+00:00", "Z"
                ),
                "availableBedsAfterReservation": nearest["available_beds"],
            }
            self.idempotency[scoped_key] = {"fingerprint": fingerprint, "body": response}
            return 201, response, False


def problem(status, title, detail, code):
    return {
        "type": "about:blank",
        "title": title,
        "status": status,
        "detail": detail,
        "code": code,
    }


class MockRequestHandler(BaseHTTPRequestHandler):
    server_version = "MedHeadContractMock/1.0"
    sys_version = ""
    service = None

    def log_message(self, _format, *_args):
        """Never log request data; the emergency position is sensitive."""

    def do_GET(self):
        route = urlsplit(self.path)
        if route.path == "/" and not route.query:
            self.send_bytes(200, "text/html; charset=utf-8", INDEX_HTML.encode("utf-8"))
            return
        if route.path == "/openapi.yaml" and not route.query:
            try:
                contract = CONTRACT_PATH.read_bytes()
            except OSError:
                self.send_problem(503, "Contrat indisponible", "Le fichier OpenAPI est introuvable.", "SERVICE_UNAVAILABLE")
                return
            self.send_bytes(200, "application/yaml; charset=utf-8", contract)
            return
        if route.path == "/health" and not route.query:
            self.send_bytes(200, "application/json", b'{"status":"UP","service":"medhead-contract-mock"}')
            return
        self.send_problem(404, "Ressource introuvable", "La ressource demandée n'existe pas.", "NOT_FOUND")

    def do_POST(self):
        if self.path != API_PATH:
            self.send_problem(404, "Ressource introuvable", "La ressource demandée n'existe pas.", "NOT_FOUND")
            return

        authorization = self.headers.get("Authorization", "")
        if authorization != "Bearer " + MOCK_TOKEN:
            self.send_problem(
                401,
                "Authentification requise",
                "Le mock attend le jeton local de démonstration.",
                "UNAUTHENTICATED",
                extra_headers={"WWW-Authenticate": "Bearer"},
            )
            return

        key = self.headers.get("Idempotency-Key", "")
        if not 1 <= len(key) <= 128:
            self.send_problem(
                400,
                "Clé d'idempotence requise",
                "Fournir un en-tête Idempotency-Key de 1 à 128 caractères.",
                "BAD_REQUEST",
            )
            return

        content_type = self.headers.get("Content-Type", "").split(";", 1)[0].strip().lower()
        if content_type != "application/json":
            self.send_problem(400, "Type de contenu invalide", "Le corps doit être au format JSON.", "BAD_REQUEST")
            return

        try:
            content_length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            content_length = 0
        if content_length <= 0 or content_length > MAX_BODY_BYTES:
            self.send_problem(400, "Corps invalide", "La taille du corps JSON est invalide.", "BAD_REQUEST")
            return
        try:
            payload = json.loads(self.rfile.read(content_length))
        except (json.JSONDecodeError, UnicodeDecodeError):
            self.send_problem(400, "JSON invalide", "Le corps JSON ne peut pas être interprété.", "BAD_REQUEST")
            return
        validation_error = self.validate_payload(payload)
        if validation_error:
            self.send_problem(422, "Demande invalide", validation_error[0], validation_error[1])
            return

        principal = authorization[len("Bearer ") :]
        status, body, replayed = self.service.reserve(principal, key, payload)
        self.send_json(status, body, replayed=replayed)

    @staticmethod
    def validate_payload(payload):
        if not isinstance(payload, dict) or set(payload) != {"specialty", "location"}:
            return "Le corps doit contenir uniquement specialty et location.", "INVALID_REQUEST"
        specialty = payload.get("specialty")
        if not isinstance(specialty, str) or specialty not in SPECIALTIES:
            return "La spécialité n'est pas prise en charge.", "UNSUPPORTED_SPECIALTY"
        location = payload.get("location")
        if not isinstance(location, dict) or set(location) != {"latitude", "longitude"}:
            return "La position doit contenir latitude et longitude.", "INVALID_LOCATION"
        latitude = location["latitude"]
        longitude = location["longitude"]
        if (
            isinstance(latitude, bool)
            or isinstance(longitude, bool)
            or not isinstance(latitude, (int, float))
            or not isinstance(longitude, (int, float))
            or not math.isfinite(latitude)
            or not math.isfinite(longitude)
            or not -90 <= latitude <= 90
            or not -180 <= longitude <= 180
        ):
            return "Latitude ou longitude hors limites.", "INVALID_LOCATION"
        return None

    def send_problem(self, status, title, detail, code, extra_headers=None):
        body = problem(status, title, detail, code)
        self.send_json(status, body, extra_headers=extra_headers)

    def send_json(self, status, body, replayed=None, extra_headers=None):
        headers = dict(extra_headers or {})
        if replayed is not None:
            headers["Idempotency-Replayed"] = "true" if replayed else "false"
        self.send_bytes(
            status,
            "application/problem+json" if status >= 400 else "application/json",
            json.dumps(body, separators=(",", ":")).encode("utf-8"),
            headers,
        )

    def send_bytes(self, status, content_type, body, extra_headers=None):
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        for name, value in (extra_headers or {}).items():
            self.send_header(name, value)
        self.end_headers()
        self.wfile.write(body)


class ReusableThreadingHTTPServer(ThreadingHTTPServer):
    allow_reuse_address = True
    daemon_threads = True


def make_server(host="127.0.0.1", port=8088):
    """Create a fresh local mock instance with isolated in-memory reservations."""
    handler = type("MedHeadMockHandler", (MockRequestHandler,), {"service": MockService()})
    return ReusableThreadingHTTPServer((host, port), handler)


def main() -> None:
    parser = argparse.ArgumentParser(description="Démarrer le mock local du contrat MedHead.")
    parser.add_argument("--host", default="127.0.0.1", help="Adresse d'écoute (localhost uniquement par défaut).")
    parser.add_argument("--port", type=int, default=8088, help="Port HTTP (8088 par défaut).")
    args = parser.parse_args()
    server = make_server(args.host, args.port)
    host, port = server.server_address
    print(f"Mock MedHead prêt : http://{host}:{port}/")
    print("Jeton local : mock-token (aucune authentification JWT réelle n'est effectuée par le mock).")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
