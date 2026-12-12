package com.company.aicoding.ui;

import com.company.aicoding.account.ModelGatewayIdentity;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;

final class RetrievalModels {
    static final String BASE="http://20.14.3.210:8089/gateway/";
    static final String[] defaults={
        BASE+"embedding/v1/embeddings", "bge-m3", "",
        BASE+"rerank/v1/rerank", "qwen3_rerank_4b", ""
    };
    static final String[] keys={"embedding.url","embedding.model","embedding.key","rerank.url","rerank.model","rerank.key"};
    static final ObjectMapper json=new ObjectMapper();
    final Properties settings=new Properties();
    private final Set<Integer> fallbackEndpoints=new HashSet<>();
    RetrievalModels(Path home) throws IOException {
        Path file=home.resolve("retrieval.properties");
        if(Files.exists(file))try(InputStream in=Files.newInputStream(file)){settings.load(in);}
    }
    String value(int i){
        if(i!=1 && i!=4)return settings.getProperty(keys[i],defaults[i]);
        boolean intranetPreset=defaults[i-1].equals(value(i-1));
        String configured=settings.getProperty(keys[i],intranetPreset?defaults[i]:"");
        if(intranetPreset && (i==1 && "BEG-M3".equalsIgnoreCase(configured)
                || i==4 && "Qwen3-Reranker-4B".equalsIgnoreCase(configured)))return defaults[i];
        return configured;
    }
    static void configure(Component owner)throws IOException {
        Path home=KnowledgeLibrary.home();
        RetrievalModels config=new RetrievalModels(home);
        JPanel panel=new JPanel(new GridLayout(0,2,6,5));
        panel.add(new JLabel("内网模型预设"));
        JButton reset=new JButton("填入内网默认");panel.add(reset);
        JTextField[] fields=new JTextField[6];
        String[] labels={"嵌入接口","嵌入模型（留空由服务选择）","嵌入 API Key","重排接口","重排模型（留空由服务选择）","重排 API Key"};
        for(int i=0;i<6;i++){panel.add(new JLabel(labels[i]));fields[i]=i%3==2?new JPasswordField(36):new JTextField(36);fields[i].setText(config.value(i));panel.add(fields[i]);}
        reset.addActionListener(e->{
            for(int i=0;i<6;i++)fields[i].setText(defaults[i]);
        });
        panel.add(new JLabel("所选资料会用于模型检索。接口不可用时回退到关键词检索。"));
        if(JOptionPane.showConfirmDialog(owner,panel,"检索模型",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        for(int i=0;i<6;i++)config.settings.setProperty(keys[i],fields[i].getText().trim());
        config.settings.remove("enabled");
        Files.createDirectories(home);
        Path target=home.resolve("retrieval.properties");
        Path staging=Files.createTempFile(home,"retrieval-",".tmp");
        try{
            try(OutputStream out=Files.newOutputStream(staging)){config.settings.store(out,null);}
            try{Files.move(staging,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(staging,target,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(staging);}
        KnowledgeIndex.schedule(home);
    }
    boolean usedGatewayFallback(int endpoint){return fallbackEndpoints.contains(endpoint);}

    private JsonNode post(int endpoint,ObjectNode request)throws IOException{
        String model=value(endpoint+1);
        if(model.isEmpty() || usedGatewayFallback(endpoint))return request(endpoint,request);
        request.put("model",model);
        try{return request(endpoint,request);}
        catch(HttpFailure failure){
            if(!failure.mayRejectModel())throw failure;
            request.remove("model");
            try{
                JsonNode result=request(endpoint,request);
                fallbackEndpoints.add(endpoint);
                return result;
            }catch(IOException fallback){
                throw new IOException(failure.getMessage()+"；尝试网关默认模型也失败（"+fallback.getMessage()+"）",fallback);
            }
        }
    }

    private static final class HttpFailure extends IOException {
        final int status;

        HttpFailure(int status){
            super("HTTP "+status);
            this.status=status;
        }

        boolean mayRejectModel(){return status==400 || status==404 || status==422 || status==503;}
    }

    private JsonNode request(int i,ObjectNode body)throws IOException{
        URL endpoint=new URL(value(i));
        if(!"http".equals(endpoint.getProtocol()) && !"https".equals(endpoint.getProtocol()))
            throw new IOException("模型接口地址需使用 HTTP 或 HTTPS");
        Map<String,String> identity=ModelGatewayIdentity.headersFor(endpoint.getPath());
        HttpURLConnection c=(HttpURLConnection)endpoint.openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(4000);c.setReadTimeout(30000);c.setRequestMethod("POST");c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json");
            identity.forEach(c::setRequestProperty);
            if(!identity.isEmpty())c.setRequestProperty("X-AI-Trace-Id",UUID.randomUUID().toString());
            if(!value(i+2).isEmpty())c.setRequestProperty("Authorization","Bearer "+value(i+2));
            try(OutputStream out=c.getOutputStream()){json.writeValue(out,body);}
            int status=c.getResponseCode();
            if(status!=200)throw new HttpFailure(status);
            try(InputStream in=c.getInputStream()){
                JsonNode response=json.readTree(in);
                if(response==null || !response.isObject())throw new IOException("模型接口返回了空响应或非 JSON 对象");
                return response;
            }
        }finally{c.disconnect();}
    }
    static final class Embeddings {
        final String model;
        final String revision;
        final List<double[]> vectors;
        final boolean fallback;

        Embeddings(JsonNode response,List<double[]> vectors,boolean fallback){
            model=response.path("model").asText("");
            revision=response.path("model_version").asText("");
            this.vectors=vectors;
            this.fallback=fallback;
        }
    }

    Embeddings embed(List<String> texts)throws IOException{
        ObjectNode req=json.createObjectNode();req.set("input",json.valueToTree(texts));
        JsonNode response=post(0,req);
        JsonNode data=response.path("data");
        List<double[]> vectors=new ArrayList<>(Collections.nCopies(texts.size(),null));
        for(JsonNode row:data){
            int i=row.path("index").asInt(-1);JsonNode v=row.path("embedding");
            if(i<0||i>=texts.size()||vectors.get(i)!=null||!v.isArray()||v.size()==0)throw new IOException("嵌入响应格式错误");
            double[] a=json.treeToValue(v,double[].class);double norm=0;for(double x:a)norm+=x*x;
            if(!(norm>0)||!Double.isFinite(norm))throw new IOException("无效向量");
            for(int j=0;j<a.length;j++)a[j]/=Math.sqrt(norm);vectors.set(i,a);
        }
        if(vectors.contains(null))throw new IOException("嵌入结果缺失");return new Embeddings(response,vectors,usedGatewayFallback(0));
    }
    List<Integer> rerank(String query,List<String> texts)throws IOException{
        ObjectNode req=json.createObjectNode();req.put("query",query);req.set("documents",json.valueToTree(texts));req.put("top_n",Math.min(4,texts.size()));
        List<Integer> order=new ArrayList<>();
        for(JsonNode row:post(3,req).path("results")){int i=row.path("index").asInt(-1);if(i<0||i>=texts.size()||order.contains(i))throw new IOException("重排响应格式错误");order.add(i);}
        if(order.isEmpty())throw new IOException("重排结果为空");return order;
    }
}
