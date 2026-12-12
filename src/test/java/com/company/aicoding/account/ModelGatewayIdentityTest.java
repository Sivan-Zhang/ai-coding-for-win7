package com.company.aicoding.account;

import com.company.aicoding.ui.KnowledgeIndex;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.Assert.*;

public class ModelGatewayIdentityTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    private final ObjectMapper json=new ObjectMapper();

    @Test public void retrievalSendsRealIdentityForBothGatewayRoutesOnly() throws Exception {
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        Set<String> traces=ConcurrentHashMap.newKeySet();
        String embeddings="/gateway/embedding/v1/embeddings",rerank="/gateway/rerank/v1/rerank";
        server.createContext(embeddings,exchange->{
            if(!accepted(exchange,traces))return;
            try{
                int count=json.readTree(exchange.getRequestBody()).path("input").size();
                ObjectNode body=json.createObjectNode().put("model","bge-m3");
                com.fasterxml.jackson.databind.node.ArrayNode rows=body.putArray("data");
                for(int i=0;i<count;i++)rows.addObject().put("index",i).putArray("embedding").add(1).add(0);
                reply(exchange,body);
            }finally{exchange.close();}
        });
        server.createContext(rerank,exchange->{
            if(!accepted(exchange,traces))return;
            try{
                json.readTree(exchange.getRequestBody());
                ObjectNode body=json.createObjectNode();
                body.putArray("results").addObject().put("index",0);
                reply(exchange,body);
            }finally{exchange.close();}
        });
        server.start();
        AccountClient.Session previous=UsageTracker.session();
        try{
            assertTrue(ModelGatewayIdentity.headersFor("/v1/embeddings").isEmpty());
            assertTrue(ModelGatewayIdentity.headersFor("/v1/rerank").isEmpty());
            UsageTracker.use(AccountClient.offlineGuest());
            Path library=temp.newFolder().toPath();
            String base="http://127.0.0.1:"+server.getAddress().getPort();
            Files.write(library.resolve("retrieval.properties"),
                    ("embedding.url="+base+embeddings+"\nrerank.url="+base+rerank+"\n").getBytes(StandardCharsets.US_ASCII));
            Files.write(library.resolve("policy.txt"),"来源：制度\n差旅需要主管审批。".getBytes(StandardCharsets.UTF_8));
            assertTrue(KnowledgeIndex.search(library,"差旅",true).status.contains("请先使用工号登录"));
            assertTrue(traces.isEmpty());

            UsageTracker.use(new AccountClient.Session("","20017618",json.createObjectNode()));
            KnowledgeIndex.Result result=KnowledgeIndex.search(library,"差旅",true);
            assertTrue(result.status,result.status.contains("向量 + 重排"));
            assertEquals(3,traces.size());
        }finally{
            UsageTracker.use(previous);
            server.stop(0);
        }
    }

    private boolean accepted(HttpExchange exchange,Set<String> traces)throws IOException {
        String trace=exchange.getRequestHeaders().getFirst("X-AI-Trace-Id");
        boolean valid="jm-system".equals(exchange.getRequestHeaders().getFirst("X-AI-App-Id"))
                && "ZM-Agent".equals(exchange.getRequestHeaders().getFirst("X-AI-Agent-Id"))
                && "20017618".equals(exchange.getRequestHeaders().getFirst("X-AI-User-Account"))
                && trace!=null && traces.add(trace);
        if(!valid){exchange.sendResponseHeaders(400,-1);exchange.close();}
        return valid;
    }

    private void reply(HttpExchange exchange,ObjectNode body)throws IOException {
        byte[] encoded=json.writeValueAsBytes(body);
        exchange.sendResponseHeaders(200,encoded.length);
        exchange.getResponseBody().write(encoded);
    }
}
