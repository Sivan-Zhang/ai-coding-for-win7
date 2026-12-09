package com.company.aicoding.office;

/** Curated local layouts; no network or Python dependencies. */
public final class OfficeTemplates {
    public static final String[] NAMES={"自动选择模板","PPT · 公开工作汇报","PPT · 商务蓝","PPT · 极简白","PPT · 深色科技","PPT · 党政工作汇报","PPT · 年终总结","Word · 正式报告","Word · 会议纪要","Excel · 数据报表","Excel · 任务台账"};
    public static boolean validChoice(String choice){if(choice==null)return false;if(choice.isEmpty()||java.util.Arrays.asList(NAMES).contains(choice))return true;try{return choice.startsWith("template:")&&new OfficeLibrary().list().containsKey(choice.substring(9));}catch(java.io.IOException ex){return false;}}
    public static String guidance(String choice){
        if(choice==null||choice.trim().isEmpty()||choice.equals(NAMES[0]))return "";
        if (choice.equals("PPT · 公开工作汇报") || choice.equals("template:" + OfficeLibrary.PUBLIC_REPORT_ID)) {
            return "用户选择内置公开工作汇报模板。制作PPT时先根据用户要求写出每页实际内容，再调用 officeCreateFromTemplate 一次生成成品。"
                    + "paths 指定新 PPTX，query={id:'public-work-report.pptx',title:封面标题,department:可选,date:可选,pages:[{title:页标题,text:实际正文}]}。"
                    + "正文默认由程序排版。每页给实际材料，引用原文用 quote 字段加 text 解读，流程用 steps:[{label,detail}]，对照用 text/rightText，表格用 rows，图文用 image/text；真实量化数据可选 metrics 或 bars，不编造指标。"
                    + "内置工具会保留模板封面、正文底版和结束页，无需 Python 脚本。生成后用 officeRenderPages 核对内容和布局；失败按工具报错修正后重试。";
        }
        if(choice.startsWith("template:")||choice.contains("党政工作汇报")||choice.contains("年终总结")){String id=choice.startsWith("template:")?choice.substring(9):choice.contains("党政")?"gov-work-report.pptx":"annual-review.pptx";return "用户指定本地真实模板ID="+id+"。先skillRead读取builtin-presentation-design或相应办公Skill；officeTemplates inspect读取模板页/对象；用officeCreateFromTemplate创建目标副本，选择示例页再增量修改。先确认用户本次确实要求制作文档，普通问题不强制生成文件。officeAssets提供离线图形，officeRenderPages按批回传页面图审核。";}
        String theme=choice.contains("深色")?"dark":choice.contains("极简")?"minimal":"blue";
        String body="用户选择办公模板："+choice+"。请使用officeWrite；JSON顶层theme=\""+theme+"\"。优先保留用户提供的参考内容，分批增量创建；模板不替代用户本次目标。";
        if(choice.startsWith("PPT"))return body+"采用16:9；slide支持cover/section/content/twoColumn/metrics/timeline/bars/imageRight。根据资料交替使用适当版式，不要全是标题加正文。metrics/timeline/bars使用items，imageRight用image指定已有图片；没有真实数据不编造指标，每页一个观点，长内容拆页。";
        if(choice.contains("会议"))return body+"使用docx：会议主题、时间地点、参会人员、讨论事项、决议、待办表格；缺失信息明确留空，不编造。";
        if(choice.startsWith("Word"))return body+"使用docx：标题、摘要、分级章节、必要表格、结论；保持段落层级，修改前officeRead定位。";
        if(choice.contains("任务"))return body+"使用xlsx：任务、负责人、开始日期、截止日期、状态、备注；header操作设置标题行样式，冻结标题行，不编造负责人或日期。";
        return body+"使用xlsx：数据、汇总分开工作表；使用真实公式，header操作设置标题行样式，冻结标题行，合计行标明单位。";
    }
    public static void export(java.io.File directory)throws java.io.IOException{
        directory=directory.getCanonicalFile();
        java.nio.file.Files.createDirectories(directory.toPath());OfficeTools tools=new OfficeTools();
        for(String theme:new String[]{"blue","minimal","dark"}){
            java.io.File file=new java.io.File(directory,"PPT-"+theme+".pptx");if(!file.exists())tools.write(directory,file,"{\"create\":true,\"theme\":\""+theme+"\",\"operations\":[{\"op\":\"slide\",\"layout\":\"cover\",\"title\":\"汇报主题\",\"text\":\"汇报人 · 日期\"},{\"op\":\"slide\",\"layout\":\"twoColumn\",\"title\":\"分析与行动\",\"text\":\"现状与关键事实\\n请替换为真实资料\",\"rightTitle\":\"下一步计划\",\"rightText\":\"行动 · 负责人 · 时间\"},{\"op\":\"slide\",\"title\":\"结论\",\"text\":\"核心结论\\n需要协调的事项\"}]}");
        }
        com.fasterxml.jackson.databind.ObjectMapper mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        for(String name:new String[]{"Word-正式报告","Word-会议纪要"}){
            java.io.File file=new java.io.File(directory,name+".docx");if(file.exists())continue;
            com.fasterxml.jackson.databind.node.ObjectNode spec=mapper.createObjectNode().put("create",true);com.fasterxml.jackson.databind.node.ArrayNode ops=spec.putArray("operations");
            ops.addObject().put("op","paragraph").put("heading",1).put("text",name.substring(5));
            String[] sections=name.contains("会议")?new String[]{"会议信息","讨论事项","会议决议","后续行动"}:new String[]{"摘要","一、背景与目标","二、分析方法与依据","三、结果与发现","四、结论与建议"};
            for(String section:sections){ops.addObject().put("op","paragraph").put("heading",2).put("text",section);ops.addObject().put("op","paragraph").put("text",section.equals("会议信息")?"时间：________  地点：________\n主持人：________  参会人员：________":"[请根据真实资料填写]");}
            com.fasterxml.jackson.databind.node.ArrayNode rows=ops.addObject().put("op","table").putArray("rows");rows.addArray().add("行动事项").add("负责人").add("完成时间");rows.addArray().add("").add("").add("");tools.write(directory,file,mapper.writeValueAsString(spec));
        }
        for(String name:new String[]{"Excel-数据报表","Excel-任务台账"}){
            java.io.File file=new java.io.File(directory,name+".xlsx");if(file.exists())continue;
            com.fasterxml.jackson.databind.node.ObjectNode spec=mapper.createObjectNode().put("create",true);com.fasterxml.jackson.databind.node.ArrayNode ops=spec.putArray("operations");String sheet=name.contains("数据")?"数据":"任务";
            com.fasterxml.jackson.databind.node.ArrayNode rows=ops.addObject().put("op","cells").put("sheet",sheet).putArray("rows"),header=rows.addArray();
            for(String label:name.contains("数据")?new String[]{"指标","数值","单位","备注"}:new String[]{"任务编号","任务名称","负责人","开始日期","截止日期","状态","备注"})header.add(label);
            ops.addObject().put("op","header").put("sheet",sheet).put("row",0);
            for(int c=0;c<header.size();c++)ops.addObject().put("op","columnWidth").put("sheet",sheet).put("column",c).put("width",c==header.size()-1?36:20);
            if(name.contains("数据")){com.fasterxml.jackson.databind.node.ArrayNode summary=ops.addObject().put("op","cells").put("sheet","汇总").putArray("rows");summary.addArray().add("统计项").add("结果");summary.addArray().add("数值合计").add("=SUM('数据'!B2:B1000)");summary.addArray().add("已填写指标数").add("=COUNTA('数据'!A2:A1000)");ops.addObject().put("op","header").put("sheet","汇总").put("row",0);ops.addObject().put("op","columnWidth").put("sheet","汇总").put("column",0).put("width",24);}
            tools.write(directory,file,mapper.writeValueAsString(spec));
        }
    }
    public static void main(String[] args)throws Exception{if(args.length!=1)throw new IllegalArgumentException("指定模板输出目录");export(new java.io.File(args[0]));System.out.println("已生成7份办公模板");}
}
