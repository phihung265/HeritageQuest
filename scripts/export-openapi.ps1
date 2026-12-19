#Requires -Version 7.0
param([string]$Project='heritagequest-web')
$ErrorActionPreference='Stop'
$directory=Join-Path $PSScriptRoot '../docs/openapi'
$null=New-Item -ItemType Directory -Force -Path $directory
$source=@'
import json,urllib.request
all_docs={}
for service,port in [('poi',8081),('tour',8082),('checkin',8080),('progress',8083),('reward-service',8085)]:
    with urllib.request.urlopen(f'http://{service}:{port}/v3/api-docs',timeout=25) as response:
        spec=json.load(response)
    assert spec['paths'],service
    spec['info']['title']='HeritageQuest / '+service
    spec['servers']=[{'url':'http://localhost:5180','description':'Local web gateway (/api/v1 only)'},
                     {'url':f'http://{service}:{port}','description':'Private Compose network'}]
    for path,methods in spec['paths'].items():
        if path.startswith('/api/v1/'):
            spec.setdefault('components',{}).setdefault('securitySchemes',{})['gatewayJWT']={'type':'http','scheme':'bearer','bearerFormat':'JWT'}
            for method in methods.values():
                if not isinstance(method,dict): continue
                method['security']=[{'gatewayJWT':[]}]
                if 'parameters' in method:
                    method['parameters']=[p for p in method['parameters'] if p.get('name') not in ('X-User-Id','X-User-Role')]
                    for p in method['parameters']:
                        if p.get('name')=='Idempotency-Key' and 'pattern' in p['schema']:
                            p['schema']['pattern']=p['schema']['pattern'].replace('(?i)','').replace('a-f','a-fA-F').replace('89ab','89abAB')
    all_docs[service]=spec
print(json.dumps(all_docs,ensure_ascii=True))
'@
$raw=$source | docker run --rm -i --network "${Project}_default" python:3.12-alpine python -
if ($LASTEXITCODE) {throw 'Check the project name and service readiness.'}
$docs=$raw|ConvertFrom-Json -AsHashtable -Depth 100
foreach ($name in $docs.Keys) {
    Write-Host "$name $($docs[$name].paths.Count) paths"
    $docs[$name]|ConvertTo-Json -Depth 100|Set-Content -Encoding utf8 (Join-Path $directory "$name.json")
}
