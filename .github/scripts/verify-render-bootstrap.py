"""Read-only liveness/SHA verification for the explicitly admitted TACTIX bootstrap."""
import json
import os
import re
import sys
import urllib.error
import urllib.request

ORIGIN = 'https://fc-mobile-27.onrender.com'
LIMIT = 16_384

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None

def observe(opener, path, expected_status):
    try:
        response = opener.open(ORIGIN + path, timeout=30)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        if response.status != expected_status:
            raise ValueError('unexpected HTTP status')
        raw = response.read(LIMIT + 1)
        if len(raw) > LIMIT:
            raise ValueError('response too large')
        return json.loads(raw)

def verify(expected, opener):
    if not re.fullmatch('[0-9a-f]{40}', expected):
        raise ValueError('invalid SHA')
    live = observe(opener, '/healthz', 200)
    version = observe(opener, '/version', 200)
    ready = observe(opener, '/readyz', 503)
    status = observe(opener, '/v1/status', 200)
    unauth = observe(opener, '/v1/notion/pages', 401)
    if live != {'status': 'ok', 'project': 'FC-MOBILE_27'} or version != {'project': 'FC-MOBILE_27', 'sha': expected}:
        raise ValueError('wrong project or deployed SHA')
    if ready.get('status') != 'NOT_PROVEN' or status.get('project') != 'FC-MOBILE_27':
        raise ValueError('unexpected readiness')
    services = status.get('services')
    if not isinstance(services, dict) or set(services) != {'supabase','notion','google_drive','render'} or any(x != {'status':'NOT_PROVEN'} for x in services.values()):
        raise ValueError('unexpected provider integration state')
    if unauth.get('detail') != 'Authentication required':
        raise ValueError('unexpected unauthenticated response')

if __name__ == '__main__':
    try:
        if os.environ.get('GITHUB_REPOSITORY') != 'SvenKulessa/TACTIX-AI':
            raise ValueError('repository mismatch')
        verify(os.environ['EXPECTED_HEAD'], urllib.request.build_opener(NoRedirect))
    except (OSError, ValueError, TypeError, KeyError):
        print('Render bootstrap verification failed; no deployment proven', file=sys.stderr)
        raise SystemExit(1)
    print('Exact deployed TACTIX bootstrap liveness verified; providers remain NOT_PROVEN')
