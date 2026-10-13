import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {executeIsolated,probeExecution} from '../src/execution.mjs';
import {stageText,stageDelete} from '../src/project-tools.mjs';
import {loadConfig} from '../src/server.mjs';
test('隔离执行不可用时不回退到宿主终端',async()=>{assert.equal((await probeExecution()).available,false);await assert.rejects(()=>executeIsolated({executionAuthorized:true},{command:'echo unsafe'}),/未配置/);});
test('真实隔离执行：暂存代码与可写临时副本、正式文件不变、无宿主文件和密钥',async t=>{
  if(!process.env.CODEWISE_TEST_SANDBOX){t.skip('仅在明确启用隔离环境回归时运行');return;}
  const config=await loadConfig();
  if(!config.execution||config.execution.backend==='disabled')config.execution={backend:process.platform==='win32'?'wsl-bwrap':'bwrap',distribution:'Ubuntu',nodeRuntime:process.platform==='win32'?'runtime/node-linux':process.execPath};
  const ready=await probeExecution(config.execution);assert.equal(ready.available,true,ready.message);
  const root=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-sandbox-')),projectRoot=path.join(root,'files'),metadataRoot=path.join(root,'meta');await fs.mkdir(projectRoot);await fs.mkdir(path.join(metadataRoot,'staged'),{recursive:true});
  try {
    await fs.writeFile(path.join(projectRoot,'calculation.py'),'def add(a,b): return a-b\n');
    const options={projectRoot,metadataRoot,maxFiles:100,execution:config.execution,executionAuthorized:true};
    assert.equal(ready.java?.compiler,true,'需要包内Linux JDK或配置execution.javaHome');
    await fs.writeFile(path.join(projectRoot,'Hello.java'),'public class Hello { public static void main(String[] args) { System.out.println("JAVA_PASS"); } }\n');
    const java=await executeIsolated(options,{command:'javac -encoding UTF-8 Hello.java && java Hello'});assert.equal(java.exitCode,0,JSON.stringify(java));assert.match(java.stdout,/JAVA_PASS/);
    await assert.rejects(()=>fs.access(path.join(projectRoot,'Hello.class')));
    assert.match(ready.python?.version||'',/Python 3/);
    const alias=await executeIsolated(options,{command:'python -c "print(123)"'});assert.equal(alias.exitCode,0,JSON.stringify(alias));assert.match(alias.stdout,/123/);
    const packages=path.join(root,'python-packages');await fs.mkdir(packages);await fs.writeFile(path.join(packages,'codewise_offline_fixture.py'),'value=42\n');
    const dependency=await executeIsolated({...options,execution:{...options.execution,pythonPackages:packages}},{command:'python -c "import codewise_offline_fixture; print(codewise_offline_fixture.value)"'});assert.equal(dependency.exitCode,0,JSON.stringify(dependency));assert.match(dependency.stdout,/42/);
    const failing=await executeIsolated(options,{command:'python3 -c "from calculation import add; assert add(2,3)==5"'});assert.notEqual(failing.exitCode,0);
    await stageText(projectRoot,metadataRoot,'calculation.py','def add(a,b): return a+b\n');
    await fs.writeFile(path.join(projectRoot,'obsolete.txt'),'old');await stageDelete(projectRoot,metadataRoot,'obsolete.txt','用户要求删除');
    const tested=await executeIsolated(options,{command:"python3 -c 'from calculation import add; assert add(2,3)==5; print(\"PASS\")'"});assert.equal(tested.exitCode,0,JSON.stringify(tested));assert.match(tested.stdout,/PASS/);
    const boundary=await executeIsolated(options,{command:'test ! -e /workspace/obsolete.txt && test ! -e /mnt/c && test ! -e /home/Seven_PC && test -z "$CODEWISE_MODEL_KEY" && printf temporary > /workspace/calculation.py && echo ISOLATED'});assert.equal(boundary.exitCode,0,JSON.stringify(boundary));assert.equal(await fs.readFile(path.join(projectRoot,'obsolete.txt'),'utf8'),'old');
    assert.match(await fs.readFile(path.join(projectRoot,'calculation.py'),'utf8'),/a-b/);
    const node=await executeIsolated(options,{command:'node -e "console.log(2+3)"'});assert.equal(node.exitCode,0,JSON.stringify(node));assert.match(node.stdout,/5/);
    const timeout=await executeIsolated(options,{command:'sleep 10',timeoutSeconds:1});assert.notEqual(timeout.exitCode,0);
    assert.equal(timeout.timedOut,true);assert.match(timeout.guidance,/已终止/);
    const missing=await executeIsolated(options,{command:'python3 -c "import codewise_missing_dependency_42"'});assert.notEqual(missing.exitCode,0);assert.match(missing.guidance,/离线安装/,JSON.stringify(missing));
  } finally {await fs.rm(root,{recursive:true,force:true});}
},{timeout:90000});
