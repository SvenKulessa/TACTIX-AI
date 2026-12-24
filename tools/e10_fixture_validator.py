"""Offline synthetic E10 fixture validation; not an administrative collector.

No third-party dependencies, network, environment credential access, workflow
dispatch, restoration, or authorization. Policy expectations are NOT provider
observations. `rulesets` is the complete Main-applicable projection only,
not all provider rulesets. JSON input is limited and never echoed.
"""
import json
import re
import sys

SCHEMA = 'TACTIX_E10_FIXTURE_V2'
REPOSITORY = 'SvenKulessa/TACTIX-AI'
RULE_IDS = {30271804,30271993}
ENDPOINTS = {'repository','main','protection','rulesets','actions','workflow_permissions','admin_environment','verify_environment'}
KEYS = {'schema','kind','repository','main_sha','http','rulesets','rulesets_complete','rulesets_scope','admin_environment','verify_environment','main_protected','workflow_permissions'}
MAX_JSON_BYTES = 65536


def result(errors):
    return {'schema':'TACTIX_E10_FIXTURE_RESULT_V2',
            'fixture_validation':'FAIL' if errors else 'PASS','errors':sorted(errors),
            'provider_readback':'NOT_PROVEN','execution_admission':'NOT_ADMITTED',
            'atomic_claim':'NOT_PROVEN','gates':{g:'NOT_PROVEN' for g in ('G01','G02','G03','G04','G05')},
            'merge_authorization':'NOT_PROVEN'}


def validate_fixture(data, expected_main_sha):
    errors=set()
    def require(ok,code):
        if not ok: errors.add(code)
    def shape(obj,keys):
        return type(obj) is dict and obj.keys()==keys
    def valid_sha(value):
        return type(value) is str and re.fullmatch(r'[a-f0-9]{40}',value) is not None
    require(valid_sha(expected_main_sha),'EXPECTED_SHA_INVALID')
    if not shape(data,KEYS):
        return result(errors|{'SHAPE_INVALID'})
    require(data['schema']==SCHEMA,'SCHEMA_INVALID')
    require(data['kind']=='SYNTHETIC_FIXTURE','LIVE_INPUT_FORBIDDEN')
    require(data['repository']==REPOSITORY,'REPOSITORY_MISMATCH')
    require(valid_sha(data['main_sha']) and data['main_sha']==expected_main_sha,'SHA_MISMATCH')
    require(data['main_protected'] is True,'MAIN_NOT_PROTECTED')
    http=data['http']
    if not shape(http,ENDPOINTS):
        errors.add('HTTP_SHAPE_INVALID')
    else:
        for endpoint in sorted(ENDPOINTS):
            status=http[endpoint]
            # Protection 404 is ambiguous, not proof of absent protections.
            if type(status) is not int or status!=200: errors.add('HTTP_'+endpoint.upper()+'_NOT_PROVEN')
    require(data['rulesets_complete'] is True,'RULESET_PAGINATION_INCOMPLETE')
    require(data['rulesets_scope']=='MAIN_APPLICABLE_ONLY','RULESET_SCOPE_UNPROVEN')
    rules=data['rulesets']
    if type(rules) is not list or len(rules)>1000:
        errors.add('RULESET_SHAPE_INVALID')
    else:
        ids=set()
        for rule in rules:
            if not shape(rule,{'id','active','main_applies','bypass_count'}):
                errors.add('RULESET_SHAPE_INVALID'); continue
            rid=rule['id']
            if type(rid) is not int or rid<=0 or rid in ids:
                errors.add('RULESET_ID_INVALID'); continue
            ids.add(rid)
            require(rule['active'] is True,'RULESET_NOT_ACTIVE')
            require(rule['main_applies'] is True,'RULESET_MAIN_SCOPE_UNPROVEN')
            require(type(rule['bypass_count']) is int and rule['bypass_count']==0,'RULESET_BYPASS_UNPROVEN')
        require(ids==RULE_IDS,'RULESET_SET_DRIFT')
    admin=data['admin_environment']
    require(shape(admin,{'name','branch_policy_complete','allowed_refs','admin_can_bypass'})
            and admin['name']=='TACTIX-AI' and admin['branch_policy_complete'] is True
            and admin['allowed_refs']==['refs/heads/main'] and admin['admin_can_bypass'] is False,
            'ADMIN_ENV_SCOPE_UNPROVEN')
    verify=data['verify_environment']
    require(shape(verify,{'name','branch_policy_complete','allowed_refs','secret_count','variable_count','admin_can_bypass'})
            and verify['name']=='TACTIX-VERIFY' and verify['branch_policy_complete'] is True
            and verify['allowed_refs']==['refs/pull/*/merge']
            and type(verify['secret_count']) is int and verify['secret_count']==0
            and type(verify['variable_count']) is int and verify['variable_count']==0
            and verify['admin_can_bypass'] is False,'VERIFY_ENV_SCOPE_UNPROVEN')
    wp=data['workflow_permissions']
    require(shape(wp,{'default','actions_can_create_or_approve_pr'}) and wp['default']=='read'
            and wp['actions_can_create_or_approve_pr'] is False,'WORKFLOW_PERMISSION_UNPROVEN')
    return result(errors)


def _unique_pairs(pairs):
    out={}
    for key,value in pairs:
        if key in out: raise ValueError('duplicate key')
        out[key]=value
    return out


def _reject_constant(_):
    raise ValueError('nonfinite JSON constant')


def validate_json(raw,expected_main_sha):
    if type(raw) is not bytes or len(raw)>MAX_JSON_BYTES:
        return result({'INPUT_TOO_LARGE_OR_INVALID'})
    try:
        data=json.loads(raw.decode('utf-8'),object_pairs_hook=_unique_pairs,parse_constant=_reject_constant)
        return validate_fixture(data,expected_main_sha)
    except (ValueError,RecursionError,UnicodeError):
        return result({'INVALID_JSON'})


def main():
    if len(sys.argv)!=2:
        checked=result({'EXPECTED_SHA_REQUIRED'})
    else:
        checked=validate_json(sys.stdin.buffer.read(MAX_JSON_BYTES+1),sys.argv[1])
    print(json.dumps(checked,sort_keys=True))
    return 0 if checked['fixture_validation']=='PASS' else 2


if __name__=='__main__':
    raise SystemExit(main())
