"""Standard-library synthetic tests. No provider/gate acceptance."""
import json
import unittest
from copy import deepcopy
from e10_fixture_validator import (validate_fixture,validate_json,SCHEMA,REPOSITORY,ENDPOINTS,RULE_IDS,MAX_JSON_BYTES)

SHA='a'*40

def fixture():
    return {'schema':SCHEMA,'kind':'SYNTHETIC_FIXTURE','repository':REPOSITORY,'main_sha':SHA,
            'http':dict.fromkeys(ENDPOINTS,200),
            'rulesets':[{'id':rid,'active':True,'main_applies':True,'bypass_count':0} for rid in sorted(RULE_IDS)],
            'rulesets_complete':True,'rulesets_scope':'MAIN_APPLICABLE_ONLY',
            'admin_environment':{'name':'TACTIX-AI','branch_policy_complete':True,'allowed_refs':['refs/heads/main'],'admin_can_bypass':False},
            'verify_environment':{'name':'TACTIX-VERIFY','branch_policy_complete':True,'allowed_refs':['refs/pull/*/merge'],'secret_count':0,'variable_count':0,'admin_can_bypass':False},
            'main_protected':True,'workflow_permissions':{'default':'read','actions_can_create_or_approve_pr':False}}

class FixtureTests(unittest.TestCase):
    def assert_offline(self,checked,error=None):
        self.assertEqual(checked['fixture_validation'],'FAIL' if error else 'PASS')
        if error: self.assertIn(error,checked['errors'])
        self.assertEqual(checked['provider_readback'],'NOT_PROVEN')
        self.assertEqual(checked['execution_admission'],'NOT_ADMITTED')
        self.assertEqual(checked['atomic_claim'],'NOT_PROVEN')
        self.assertEqual(checked['gates'],{g:'NOT_PROVEN' for g in ('G01','G02','G03','G04','G05')})
        self.assertEqual(checked['merge_authorization'],'NOT_PROVEN')
    def test_good_fixture(self):
        self.assert_offline(validate_fixture(fixture(),SHA))
    def test_good_json(self):
        self.assert_offline(validate_json(json.dumps(fixture()).encode(),SHA))
    def test_deterministic(self):
        a=fixture(); b=deepcopy(a); b['rulesets'].reverse()
        self.assertEqual(validate_fixture(a,SHA),validate_fixture(b,SHA))
    def test_missing_expected_sha(self):
        self.assert_offline(validate_fixture(fixture(),None),'EXPECTED_SHA_INVALID')
    def test_sha_mismatch(self):
        self.assert_offline(validate_fixture(fixture(),'b'*40),'SHA_MISMATCH')
    def test_negative_policy_cases(self):
        cases=[
            (lambda x:x.update(kind='LIVE'),'LIVE_INPUT_FORBIDDEN'),
            (lambda x:x.update(schema='other'),'SCHEMA_INVALID'),
            (lambda x:x.update(repository='other'),'REPOSITORY_MISMATCH'),
            (lambda x:x.update(main_protected=False),'MAIN_NOT_PROTECTED'),
            (lambda x:x['http'].pop('main'),'HTTP_SHAPE_INVALID'),
            (lambda x:x['http'].update(main=None),'HTTP_MAIN_NOT_PROVEN'),
            (lambda x:x['http'].update(protection=404),'HTTP_PROTECTION_NOT_PROVEN'),
            (lambda x:x['http'].update(admin_environment=403),'HTTP_ADMIN_ENVIRONMENT_NOT_PROVEN'),
            (lambda x:x.update(rulesets_complete=False),'RULESET_PAGINATION_INCOMPLETE'),
            (lambda x:x.update(rulesets_scope='ALL'),'RULESET_SCOPE_UNPROVEN'),
            (lambda x:x['rulesets'].pop(),'RULESET_SET_DRIFT'),
            (lambda x:x['rulesets'].append(x['rulesets'][0]),'RULESET_ID_INVALID'),
            (lambda x:x['rulesets'][0].update(active=False),'RULESET_NOT_ACTIVE'),
            (lambda x:x['rulesets'][0].update(main_applies=None),'RULESET_MAIN_SCOPE_UNPROVEN'),
            (lambda x:x['rulesets'][0].update(bypass_count=1),'RULESET_BYPASS_UNPROVEN'),
            (lambda x:x['rulesets'][0].update(bypass_count=False),'RULESET_BYPASS_UNPROVEN'),
            (lambda x:x['rulesets'][0].update(id=999),'RULESET_SET_DRIFT'),
            (lambda x:x['admin_environment']['allowed_refs'].append('refs/heads/feature'),'ADMIN_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['admin_environment'].update(admin_can_bypass=True),'ADMIN_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['admin_environment'].pop('admin_can_bypass'),'ADMIN_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['admin_environment'].update(branch_policy_complete=False),'ADMIN_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].update(secret_count=1),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].update(variable_count=1),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].update(variable_count=False),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].update(admin_can_bypass=True),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].pop('admin_can_bypass'),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].update(secret_count=False),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment']['allowed_refs'].append('refs/heads/main'),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['verify_environment'].pop('secret_count'),'VERIFY_ENV_SCOPE_UNPROVEN'),
            (lambda x:x['workflow_permissions'].update(default='write'),'WORKFLOW_PERMISSION_UNPROVEN'),
            (lambda x:x['workflow_permissions'].update(actions_can_create_or_approve_pr=True),'WORKFLOW_PERMISSION_UNPROVEN'),
            (lambda x:x.update(unexpected_private_field='fixture-secret'),'SHAPE_INVALID')]
        for i,(mutate,code) in enumerate(cases):
            with self.subTest(case=i):
                data=fixture(); mutate(data); self.assert_offline(validate_fixture(data,SHA),code)
    def test_invalid_json(self):
        for raw in (b'{"kind":"a","kind":"b"}',b'{"a":NaN}',b'{',bytes([255])):
            with self.subTest(raw_length=len(raw)):
                self.assert_offline(validate_json(raw,SHA),'INVALID_JSON')
    def test_input_bound(self):
        self.assert_offline(validate_json(b' '*(MAX_JSON_BYTES+1),SHA),'INPUT_TOO_LARGE_OR_INVALID')
    def test_redaction(self):
        checked=validate_fixture({'unexpected_private_field':'fixture-secret'},SHA)
        self.assertNotIn('fixture-secret',json.dumps(checked))

if __name__=='__main__':
    unittest.main()
