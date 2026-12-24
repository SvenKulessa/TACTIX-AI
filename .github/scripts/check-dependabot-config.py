"""Validate the repository's deliberate Dependabot coverage; not a provider scan."""
import pathlib
import sys
import yaml

class StrictLoader(yaml.SafeLoader):
    pass

def mapping(loader, node, deep=False):
    result = {}
    for key_node, value_node in node.value:
        key = loader.construct_object(key_node, deep=deep)
        if not isinstance(key, str) or key in result:
            raise ValueError('invalid or duplicate YAML key')
        result[key] = loader.construct_object(value_node, deep=deep)
    return result

StrictLoader.add_constructor(yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, mapping)

def validate(text):
    data = yaml.load(text, Loader=StrictLoader)
    if not isinstance(data, dict) or type(data.get('version')) is not int or data['version'] != 2:
        raise ValueError('Dependabot version must be integer 2')
    rows = data.get('updates')
    if not isinstance(rows, list) or not rows:
        raise ValueError('updates must be a nonempty list')
    seen = set()
    for row in rows:
        if not isinstance(row, dict):
            raise ValueError('update must be a mapping')
        eco, directory = row.get('package-ecosystem'), row.get('directory')
        if eco not in ('gradle', 'github-actions', 'pip', 'docker'):
            raise ValueError('unsupported TACTIX package ecosystem')
        if not isinstance(directory, str) or not directory.startswith('/') or '..' in pathlib.PurePosixPath(directory).parts or any(c in directory for c in '*?[]'):
            raise ValueError('expected an explicit repository-relative directory')
        if eco in ('gradle', 'github-actions') and directory != '/':
            raise ValueError('root Gradle/Actions coverage required')
        key = (eco, directory)
        if key in seen:
            raise ValueError('duplicate update scope')
        seen.add(key)
        schedule = row.get('schedule')
        if not isinstance(schedule, dict) or schedule.get('interval') not in ('daily', 'weekly', 'monthly'):
            raise ValueError('invalid or missing update schedule')
    if not {('gradle', '/'), ('github-actions', '/')} <= seen:
        raise ValueError('Gradle and GitHub Actions must both be covered')
    return seen

if __name__ == '__main__':
    try:
        validate(pathlib.Path(sys.argv[1]).read_text(encoding='utf-8'))
    except (OSError, ValueError, TypeError, yaml.YAMLError):
        print('Dependabot configuration validation failed', file=sys.stderr)
        raise SystemExit(1)
    print('Dependabot configuration valid; provider update jobs and transitive coverage are separate')
