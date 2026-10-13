import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
import {parseProperties,importDesktopConfig} from '../scripts/import-desktop-config.mjs';
test('旧版 Java Properties 解码且配置导入保留其他设置',async()=>{
  assert.deepEqual(parseProperties('# comment\napi.baseUrl=http\\://localhost/v1\nword=\\u793a\\u4f8b\nvalue=first\\\n  second'),{'api.baseUrl':'http://localhost/v1',word:'示例',value:'firstsecond'});
  const dir=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-config-'));
  try {
    const source=path.join(dir,'old.properties'),destination=path.join(dir,'config.json');
    await fs.writeFile(source,'api.baseUrl=http://localhost/v1\napi.model=test\napi.key=secret\napi.maxTokens=4096');
    await fs.writeFile(destination,JSON.stringify({port:3089,model:{contextWindow:65536}}));
    assert.deepEqual(await importDesktopConfig(source,destination),{imported:true,hasApiKey:true});
    const config=JSON.parse(await fs.readFile(destination,'utf8'));
    assert.equal(config.port,3089);assert.equal(config.model.contextWindow,65536);assert.equal(config.model.apiKey,'secret');
  } finally {await fs.rm(dir,{recursive:true,force:true});}
});
