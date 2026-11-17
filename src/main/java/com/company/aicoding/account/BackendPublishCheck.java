package com.company.aicoding.account;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.*;import java.io.*;
/** Small offline deployment check; does not require curl or administrator credentials. */
public final class BackendPublishCheck {
 public static void main(String[] args)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(args[0]+"/health").openConnection();c.setConnectTimeout(2000);c.setReadTimeout(3000);
  try{if(c.getResponseCode()!=200)throw new IOException("Health HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream()){
   if(!new ObjectMapper().readTree(in).path("uploadPreflight").asBoolean())throw new IOException("Old backend is still running");
  }}finally{c.disconnect();}
  System.out.println("Account publish feedback fix is ready");
 }
}
