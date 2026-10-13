import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
import {importSkill,listSkills,selectSkills,skillMetadata,registerSkillTools} from '../src/skills.mjs';
import yazl from 'yazl';
const content='---\nname: review-java\ndescription: Review Java safely.\n---\nCheck errors, do not run host scripts.\n';
test('Skills 导入、选择和读取仅限本用户本次选中技能',async()=>{
  const root=await fs.mkdtemp(path.join(os.tmpdir(),'codewise-skills-'));
  try {
    const alice=path.join(root,'alice'),bob=path.join(root,'bob');
    const skill=await importSkill(alice,{format:'markdown',content});
    assert.equal((await listSkills(alice)).length,1);assert.equal((await listSkills(bob)).length,0);
    await assert.rejects(()=>selectSkills(bob,[skill.id]),/不属于/);
    const selected=await selectSkills(alice,[skill.id]),tools=[];
    registerSkillTools({tools:{register:tool=>tools.push(tool)}},selected);
    assert.match((await tools[0].execute({skillId:skill.id})).text,/Check errors/);
    await assert.rejects(()=>tools[0].execute({skillId:skill.id,path:'../secret'}),/路径/);
    await assert.rejects(()=>tools[0].execute({skillId:'different'}),/未选择/);
    await assert.rejects(()=>importSkill(alice,{format:'markdown',content:'invalid'}),/YAML/);
    assert.equal((await fs.readdir(alice)).filter(n=>n.startsWith('.import-')).length,0);
    const zip=new yazl.ZipFile();zip.addBuffer(Buffer.from(content),'java-skill/SKILL.md');zip.addBuffer(Buffer.from('Example'),'java-skill/references/test.md');zip.end();const chunks=[];for await(const chunk of zip.outputStream)chunks.push(chunk);
    const packaged=await importSkill(alice,{format:'zip',data:Buffer.concat(chunks).toString('base64')});
    assert.equal(packaged.entry,'java-skill/SKILL.md');assert.equal(packaged.files,2);
  } finally {await fs.rm(root,{recursive:true,force:true});}
});
test('Skill 描述支持 YAML 多行，不接受无效名称',()=>{
  assert.equal(skillMetadata('---\nname: test\ndescription: |\n  first\n  second\n---\nbody').description,'first second');
  assert.throws(()=>skillMetadata(content.replace('review-java','../bad')),/名称/);
});
