package com.company.aicoding.ui;
final class ConversationTitles {
 private ConversationTitles(){}
 static boolean isPlaceholder(String name){return name==null||name.trim().isEmpty()||java.util.Arrays.asList("新对话","新建对话","新办公对话","数据库新对话").contains(name.trim());}
 static String fromMessage(String message){String title=(message==null?"":message).replaceAll("(?s)```.*?```"," ").replaceAll("[\\r\\n\\t]+"," ").replaceAll("\\s+"," ").trim();if(title.isEmpty())title="附件问答";return title.codePointCount(0,title.length())<=28?title:title.substring(0,title.offsetByCodePoints(0,28))+"…";}
}
