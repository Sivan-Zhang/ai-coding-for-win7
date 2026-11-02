package com.company.aicoding.ai;

/** Repairs separators only in path/paths JSON values, before JSON decodes \n or \t into controls. */
public final class ModelPathJson {
    private ModelPathJson() { }
    public static String normalize(String source) {
        if(source==null)return "";
        StringBuilder out=new StringBuilder();int copied=0;
        for(int i=0;i<source.length();i++) {
            if(source.charAt(i)!='"')continue;
            int end=end(source,i);if(end<0)break;
            String key=source.substring(i+1,end);int colon=space(source,end+1);
            if(("path".equals(key)||"paths".equals(key))&&colon<source.length()&&source.charAt(colon)==':'){
                int value=space(source,colon+1);
                if(value<source.length()&&source.charAt(value)=='"'){
                    int finish=end(source,value);if(finish<0)break;
                    out.append(source,copied,value+1).append(separators(source.substring(value+1,finish))).append('"');copied=finish+1;i=finish;continue;
                }
                if("paths".equals(key)&&value<source.length()&&source.charAt(value)=='['){
                    int at=space(source,value+1);
                    while(at<source.length()&&source.charAt(at)=='"'){
                        int finish=end(source,at);if(finish<0)break;
                        out.append(source,copied,at+1).append(separators(source.substring(at+1,finish))).append('"');copied=finish+1;i=finish;
                        at=space(source,finish+1);if(at>=source.length()||source.charAt(at)!=',')break;at=space(source,at+1);
                    }
                }
            }
            i=Math.max(i,end);
        }
        return out.append(source,copied,source.length()).toString();
    }
    private static int space(String s,int at){while(at<s.length()&&Character.isWhitespace(s.charAt(at)))at++;return at;}
    private static int end(String s,int at){for(int i=at+1;i<s.length();i++){if(s.charAt(i)=='\\')i++;else if(s.charAt(i)=='"')return i;}return -1;}
    private static String separators(String value){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);if(c!='\\'||i+1>=value.length()){out.append(c);continue;}
            char next=value.charAt(i+1);
            if(next=='u'&&i+5<value.length()&&value.substring(i+2,i+6).matches("[0-9a-fA-F]{4}")){out.append(value,i,i+6);i+=5;}
            else if(next=='"'){out.append("\\\"");i++;}
            else{out.append('/');if(next=='\\'||next=='/')i++;}
        }
        return out.toString();
    }
}
