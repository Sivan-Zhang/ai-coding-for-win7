package com.company.aicoding.agent;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CommandSafetyValidatorTest {
    @Test public void reviewedCommandsAllowScriptsButKeepSystemAndDeletionGuardrails(){
        assertEquals("",CommandSafetyValidator.validateConfirmedCommand("powershell -NoProfile -File build.ps1"));
        assertEquals("",CommandSafetyValidator.validateConfirmedCommand("cmd /c echo ok && python -u run.py"));
        assertTrue(CommandSafetyValidator.validateConfirmedCommand("del data.txt").contains("deleteFile"));
        assertTrue(CommandSafetyValidator.validateConfirmedCommand("format C:").length()>0);
        assertTrue(CommandSafetyValidator.validateConfirmedCommand("shutdown /s").length()>0);
    }
    @Test
    public void allowsDirectProjectCommands() {
        assertEquals("", CommandSafetyValidator.validate("git status"));
        assertEquals("", CommandSafetyValidator.validate("mvn -q test"));
        assertEquals("", CommandSafetyValidator.validate("mkdir generated"));
    }

    @Test
    public void rejectsShellCompositionAndOutsidePaths() {
        assertTrue(CommandSafetyValidator.validate("mvn test && echo done").length() > 0);
        assertTrue(CommandSafetyValidator.validate("type README.md > out.txt").length() > 0);
        assertTrue(CommandSafetyValidator.validate("cd ..").length() > 0);
        assertTrue(CommandSafetyValidator.validate("type C:\\secret.txt").length() > 0);
    }

    @Test
    public void allowsShellCompositionAfterExplicitApproval() {
        assertEquals("", CommandSafetyValidator.validate("mvn test && echo done", true));
        assertEquals("", CommandSafetyValidator.validate("type README.md > out.txt", true));
    }

    @Test
    public void rejectsDestructiveCommands() {
        assertTrue(CommandSafetyValidator.validate("del output.txt").length() > 0);
        assertTrue(CommandSafetyValidator.validate("git reset --hard").length() > 0);
        assertTrue(CommandSafetyValidator.validate("svn commit -m test").length() > 0);
        assertTrue(CommandSafetyValidator.validate("powershell -File build.ps1").length() > 0);
        assertTrue(CommandSafetyValidator.validate("cmd /c del file.txt").length() > 0);
    }
}
