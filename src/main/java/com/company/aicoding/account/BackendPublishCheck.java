package com.company.aicoding.account;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.*;import java.io.*;
/** Small offline deployment check; does not require curl or administrator credentials. */
public final class BackendPublishCheck {
 public static void main(String[] args)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(args[0]+"/health").openConnection();c.setConnectTimeout(2000);c.setReadTimeout(3000);
  try{if(c.getResponseCode()!=200)throw new IOException("Health HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream()){
   com.fasterxml.jackson.databind.JsonNode result=new ObjectMapper().readTree(in);
   if(!result.path("uploadPreflight").asBoolean()
      ||args.length>1&&result.path("build").asLong()!=Long.parseLong(args[1])){
    throw new IOException("Unexpected backend build");
   }
  }}finally{c.disconnect();}
  System.out.println("Account publish feedback fix is ready");
 }
}
