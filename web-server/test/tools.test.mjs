import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {registerProjectTools,proposalFiles} from '../src/project-tools.mjs';
test('定点编辑、长文档追加和分片读取只写暂存区，并检测重复追加',async()=>{
  const root=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-tools-')),files=path.join(root,'files'),meta=path.join(root,'meta');await fs.mkdir(files);await fs.mkdir(path.join(meta,'staged'),{recursive:true});
  const tools={};registerProjectTools({tools:{register:tool=>tools[tool.name]=tool}},{projectRoot:files,metadataRoot:meta,maxFiles:100});
  try {
    await fs.writeFile(path.join(files,'code.java'),'class Example { int x=1; }');
    await tools.edit_file.execute({path:'code.java',oldText:'x=1',newText:'x=2'});
    assert.equal(await fs.readFile(path.join(files,'code.java'),'utf8'),'class Example { int x=1; }');
    assert.match((await tools.read_file.execute({path:'code.java'})).text,/x=2/);
    await assert.rejects(()=>tools.edit_file.execute({path:'code.java',oldText:'not found',newText:'bad'}),/不匹配/);
    const chapter='示例'.repeat(15000);
    await tools.append_file.execute({path:'document.md',content:chapter,expectedTail:''});
    const tail=await tools.read_text_chunk.execute({path:'document.md',offset:-1,count:10});assert.equal(tail.text,chapter.slice(-10));
    await tools.append_file.execute({path:'document.md',content:'\n第二章',expectedTail:tail.text});
    await assert.rejects(()=>tools.append_file.execute({path:'document.md',content:'重复章节',expectedTail:tail.text}),/末尾不匹配/);
    const chunk=await tools.read_text_chunk.execute({path:'document.md',offset:24000,count:100});assert.equal(chunk.nextOffset,24100);
    assert.equal((await proposalFiles(meta))['code.java'].original,'class Example { int x=1; }');
    await tools.update_plan.execute({items:[{title:'验证',status:'in_progress'}]});assert.equal(JSON.parse(await fs.readFile(path.join(meta,'plan.json'),'utf8')).items.length,1);
    assert.equal(tools.run_command,undefined);
    await fs.writeFile(path.join(files,'删除.txt'),'before');await tools.delete_file.execute({path:'删除.txt',reason:'用户要求'});assert.equal(await fs.readFile(path.join(files,'删除.txt'),'utf8'),'before');assert.equal((await proposalFiles(meta))['删除.txt'].operation,'delete');await assert.rejects(()=>tools.edit_file.execute({path:'删除.txt',oldText:'before',newText:'after'}),/删除/);await assert.rejects(()=>tools.delete_file.execute({path:'../outside',reason:'用户要求'}),/路径|项目/);
    const authorized={};registerProjectTools({tools:{register:tool=>authorized[tool.name]=tool}},{projectRoot:files,metadataRoot:meta,maxFiles:100,executionAuthorized:true});assert.ok(authorized.run_command);
  } finally {await fs.rm(root,{recursive:true,force:true});}
});
