package com.company.aicoding.ui;
import java.util.*;import java.util.regex.*;import java.io.IOException;
public final class KnowledgeAnswers {
 private KnowledgeAnswers(){}
 public static List<KnowledgeLibrary.Citation> citations(String text,List<KnowledgeLibrary.Citation> available)throws IOException{
  Map<Integer,KnowledgeLibrary.Citation> known=new HashMap<Integer,KnowledgeLibrary.Citation>();for(KnowledgeLibrary.Citation c:available)known.put(c.number,c);
  List<KnowledgeLibrary.Citation> used=new ArrayList<KnowledgeLibrary.Citation>();Set<Integer> seen=new HashSet<Integer>();Matcher matcher=Pattern.compile("[\\[【［](?:引用)?(\\d{1,4})[\\]】］]").matcher(text);
  while(matcher.find()){int number=Integer.parseInt(matcher.group(1));if(!known.containsKey(number))throw new IOException("模型返回了不存在的引用["+number+"]，本次回答未通过来源核对，请重试。");if(seen.add(number))used.add(known.get(number));}
  if(!available.isEmpty()&&used.isEmpty()&&!text.contains("未找到足够依据")&&!text.contains("证据不足")&&!text.contains("依据不足"))throw new IOException("模型没有标注可核对的引用，本次回答未通过来源核对，请重试。");return used;
 }
}
