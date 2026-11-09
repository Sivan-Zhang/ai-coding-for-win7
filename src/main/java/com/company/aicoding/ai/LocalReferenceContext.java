package com.company.aicoding.ai;

import com.company.aicoding.ui.*;
import java.nio.file.*;
import java.util.*;

/** Decorates a serialized copy before token budgeting, including native/database requests. */
final class LocalReferenceContext {
    private static final String[] GOALS={"用户目标：\n","用户当前目标：\n","用户需求：\n","用户消息：\n","当前用户问题：\n","用户问题：\n","User goal:\n"};
    private LocalReferenceContext(){}
    private static boolean hasGoal(String text){for(String marker:GOALS)if(text.contains(marker))return true;return false;}
    @SuppressWarnings("unchecked") static String apply(Map<String,Object> request){
        Object raw=request.get("messages");if(!(raw instanceof List))return "";
        List<Map<String,Object>> messages=(List<Map<String,Object>>)raw;
        String memory=LocalMemory.context();
        if(!memory.isEmpty())for(Map<String,Object> message:messages)if("system".equals(message.get("role"))){String text=String.valueOf(message.get("content"));if(!text.contains("用户确认的长期参考记忆"))message.put("content",text+memory);break;}
        int target=-1;
        for(int i=messages.size()-1;i>=0;i--){Map<String,Object> message=messages.get(i);if(!"user".equals(message.get("role")))continue;String value=text(message.get("content"));if(value.startsWith("以下是刚才工具实际渲染"))continue;if(target<0)target=i;if(hasGoal(value)){target=i;break;}}
        if(target>=0){Map<String,Object> message=messages.get(target);
            String text=text(message.get("content"));
            if(text.contains("[本地知识库自动检索："))return "";
            KnowledgeIndex.Result result=KnowledgeIndex.search(Paths.get(System.getProperty("user.home"),".ai-coding-client","knowledge"),query(text));
            if(!result.context.isEmpty()){
                if(message.get("content") instanceof List){List<Object> parts=new ArrayList<Object>((List<?>)message.get("content"));Map<String,Object> part=new LinkedHashMap<String,Object>();part.put("type","text");part.put("text",result.context);parts.add(part);message.put("content",parts);}
                else message.put("content",text+result.context);
            }return result.status;
        }return "";
    }
    private static String text(Object content){if(!(content instanceof List))return content==null?"":content.toString();StringBuilder result=new StringBuilder();for(Object part:(List<?>)content)if(part instanceof Map&&"text".equals(((Map<?,?>)part).get("type")))result.append(((Map<?,?>)part).get("text")).append('\n');return result.toString();}
    static String query(String prompt){
        String selected=prompt;int latest=-1;String marker="";for(String candidate:GOALS){int at=prompt.lastIndexOf(candidate);if(at>latest){latest=at;marker=candidate;}}
        if(latest>=0)selected=prompt.substring(latest+marker.length());
        int end=selected.indexOf("\n\n");if(end>=0)selected=selected.substring(0,end);
        return selected.substring(0,Math.min(4000,selected.length()));
    }
}
