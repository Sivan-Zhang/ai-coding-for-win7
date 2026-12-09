package com.company.aicoding.extension;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.io.*;import java.nio.file.*;import java.util.*;import java.util.zip.*;import static org.junit.Assert.*;
public class SkillStoreTest{
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void exportsAnImportableTemplateAndCreatesADraftThroughTheAgentRegistry() throws Exception {
     File project = temp.newFolder("project");
     SkillStore store = new SkillStore(temp.newFolder("skills").toPath());
     Path template = temp.newFolder("template").toPath().resolve("SKILL.md");
     SkillDraft.exportTemplate(template);
     assertEquals("meeting-minutes", store.importPackage(template.toFile()));

     com.company.aicoding.agent.AgentAction action = new com.company.aicoding.agent.AgentAction();
     action.setAction(SkillDraft.TOOL);
     action.setQuery("quality-review");
     action.setMessage("用质检台账整理例会报告。");
     action.setInput("# 质量复盘\n\n保留批次号与实际数字。");
     com.company.aicoding.agent.AgentToolRegistry registry = new com.company.aicoding.agent.AgentToolRegistry(null);
     assertTrue(registry.execute(project, action).contains("quality-review/SKILL.md"));
     assertFalse(store.list().containsKey("quality-review"));
     File draft = new File(project, "quality-review/SKILL.md");
     byte[] original = Files.readAllBytes(draft.toPath());
     assertEquals("quality-review", store.importPackage(draft));
     assertTrue(store.read("quality-review", "").contains("保留批次号"));
     try {
         registry.execute(project, action);
         fail("不能覆盖现有 Skill");
     } catch (IOException expected) {
         assertArrayEquals(original, Files.readAllBytes(draft.toPath()));
     }
     action.setQuery("../outside");
     try {
         registry.execute(project, action);
         fail("不能在项目外创建 Skill");
     } catch (IOException expected) {
         assertEquals(1, project.list().length);
     }
 }
 @Test public void importsFolderAndReadsResourceWithoutExecution()throws Exception{File source=temp.newFolder("source"),home=temp.newFolder("home");Files.write(new File(source,"SKILL.md").toPath(),"---\nname: report-skill\ndescription: report helper\n---\nWrite a report".getBytes("UTF-8"));Files.write(new File(source,"example.txt").toPath(),"resource".getBytes("UTF-8"));SkillStore store=new SkillStore(home.toPath());assertEquals("report-skill",store.importPackage(source));assertTrue(store.list().containsKey("report-skill"));assertEquals("resource",store.read("report-skill","example.txt"));assertTrue(store.instructions(Collections.singleton("report-skill")).contains("Write a report"));try{store.read("report-skill","../outside");fail();}catch(IOException expected){}}
 @Test public void rejectsZipTraversalAndRemovesStaging()throws Exception{File home=temp.newFolder(),zip=temp.newFile("bad.zip");try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(zip))){out.putNextEntry(new ZipEntry("../escape"));out.write(1);out.closeEntry();}try{new SkillStore(home.toPath()).importPackage(zip);fail();}catch(IOException expected){}assertEquals(0,home.list().length);}
 @Test public void readsBuiltinReferencesAndCopiesImportedOfflineImage()throws Exception{File source=temp.newFolder(),home=temp.newFolder(),destination=new File(temp.newFolder(),"assets/picture.png");Files.write(new File(source,"SKILL.md").toPath(),"---\nname: graphic-kit\ndescription: offline graphics\n---\nUse assets/image.png".getBytes("UTF-8"));new File(source,"assets").mkdirs();byte[] bytes={1,2,3};Files.write(new File(source,"assets/image.png").toPath(),bytes);SkillStore store=new SkillStore(home.toPath());store.importPackage(source);store.copyImage("graphic-kit","assets/image.png",destination);assertArrayEquals(bytes,Files.readAllBytes(destination.toPath()));assertTrue(store.read("builtin-presentation-design","references/layouts.md").contains("指标组件"));try{store.read("builtin-presentation-design","../outside");fail();}catch(IOException expected){}}
}
