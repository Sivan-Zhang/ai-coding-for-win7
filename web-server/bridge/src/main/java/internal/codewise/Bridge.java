package internal.codewise;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.sql.*;
import java.util.*;
import org.tmatesoft.svn.core.*;
import org.tmatesoft.svn.core.internal.io.dav.DAVRepositoryFactory;
import org.tmatesoft.svn.core.internal.io.fs.FSRepositoryFactory;
import org.tmatesoft.svn.core.wc.*;

/** Trusted server adapter: input comes through stdin, never password command arguments. */
public final class Bridge {
  static final ObjectMapper JSON = new ObjectMapper();
  static Map<String,Object> obj(Object... fields) { Map<String,Object> result=new LinkedHashMap<>(); for(int i=0;i<fields.length;i+=2)result.put((String)fields[i],fields[i+1]);return result; }
  static String str(JsonNode n,String key) {return n.path(key).asText("");}
  static String cell(Object value) { if(value==null)return null;if(value instanceof Blob)return "[BLOB]";if(value instanceof Clob)return "[CLOB]";if(value instanceof byte[])return "[二进制]";String s=String.valueOf(value);return s.length()>2000?s.substring(0,2000)+"…":s; }
  public static void main(String[] args) throws Exception {
    Object result;
    try { JsonNode n=JSON.readTree(System.in);String action=str(n,"action");result=action.equals("svn")?svn(n):db(n); }
    catch(Exception error) {result=obj("error",error instanceof SQLException?"数据库操作失败，请检查连接、SQL及账号权限（SQLState="+((SQLException)error).getSQLState()+"，错误码="+((SQLException)error).getErrorCode()+"）": "连接或服务操作失败，请检查地址、认证与服务端环境", "code",error.getClass().getSimpleName());}
    System.out.println(JSON.writeValueAsString(result));
  }
  static Object svn(JsonNode n) throws Exception {
    DAVRepositoryFactory.setup();FSRepositoryFactory.setup();
    SVNClientManager manager=SVNClientManager.newInstance(SVNWCUtil.createDefaultOptions(false),SVNWCUtil.createDefaultAuthenticationManager(new File(str(n,"destination")+"-auth"),str(n,"username"),str(n,"password"),false));
    try {
      SVNUpdateClient client=manager.getUpdateClient();client.setIgnoreExternals(true);
      client.setEventHandler(new ISVNEventHandler(){public void checkCancelled(){}public void handleEvent(SVNEvent event,double progress){System.err.println("SVN_FILE");}});
      long revision=client.doExport(SVNURL.parseURIEncoded(str(n,"url")),new File(str(n,"destination")),SVNRevision.HEAD,SVNRevision.HEAD,null,false,SVNDepth.INFINITY);
      return obj("revision",revision,"ok",true);
    } finally {manager.dispose();}
  }
  static Object db(JsonNode n) throws Exception {
    String action=str(n,"action");Class.forName(str(n,"driver"));DriverManager.setLoginTimeout(10);
    Properties properties=new Properties();properties.setProperty("user",str(n,"username"));properties.setProperty("password",str(n,"password"));properties.setProperty("remarksReporting","true");properties.setProperty("oracle.net.CONNECT_TIMEOUT","10000");properties.setProperty("oracle.jdbc.ReadTimeout","20000");
    try(Connection c=DriverManager.getConnection(str(n,"url"),properties)) {
      boolean initialize=false;if(n.path("demo").asBoolean(false))try(ResultSet r=c.getMetaData().getTables(null,"PUBLIC","CW_STAFF",null)){initialize=!r.next();}
      if(initialize)try(Statement s=c.createStatement()){
        s.execute("CREATE TABLE IF NOT EXISTS CW_STAFF (ID INT PRIMARY KEY, NAME VARCHAR(80), DEPARTMENT VARCHAR(80))");
        s.execute("CREATE TABLE IF NOT EXISTS CW_ORDERS (ID INT PRIMARY KEY, STAFF_ID INT, AMOUNT DECIMAL(12,2))");
        s.execute("INSERT INTO CW_STAFF SELECT 1,'张三','研发部' WHERE NOT EXISTS (SELECT 1 FROM CW_STAFF)");
        s.execute("INSERT INTO CW_STAFF SELECT 2,'李四','生产部' WHERE NOT EXISTS (SELECT 1 FROM CW_STAFF WHERE ID=2)");
        // Seed only on first use. Changes made by confirmed SQL remain intact.
      }
      String schema=str(n,"schema");if(schema.isEmpty()){try{schema=c.getSchema();}catch(Exception ignored){}if(schema==null)schema=str(n,"username").toUpperCase(Locale.ROOT);}
      DatabaseMetaData m=c.getMetaData();
      if(action.equals("test"))return obj("ok",true,"product",m.getDatabaseProductName(),"version",m.getDatabaseProductVersion());
      if(action.equals("tables")) {
        List<Object> rows=new ArrayList<>();try(ResultSet r=m.getTables(c.getCatalog(),schema,"%",new String[]{"TABLE","VIEW"})){while(r.next()&&rows.size()<10000)rows.add(obj("schema",r.getString("TABLE_SCHEM"),"name",r.getString("TABLE_NAME"),"type",r.getString("TABLE_TYPE"),"comment",r.getString("REMARKS")));}
        return obj("tables",rows);
      }
      if(action.equals("columns")||action.equals("preview")) {
        String table=str(n,"table"); boolean found=false;
        try(ResultSet r=m.getTables(c.getCatalog(),schema,"%",new String[]{"TABLE","VIEW"})){while(r.next())if(table.equals(r.getString("TABLE_NAME"))){found=true;break;}}
        if(!found)throw new IllegalArgumentException("Unknown table");
        if(action.equals("columns")) {
          List<Object> rows=new ArrayList<>();try(ResultSet r=m.getColumns(c.getCatalog(),schema,table,"%")){while(r.next()&&rows.size()<1000)if(table.equals(r.getString("TABLE_NAME")))rows.add(obj("name",r.getString("COLUMN_NAME"),"type",r.getString("TYPE_NAME"),"length",r.getInt("COLUMN_SIZE"),"scale",r.getInt("DECIMAL_DIGITS"),"nullable",r.getInt("NULLABLE")!=DatabaseMetaData.columnNoNulls,"default",r.getString("COLUMN_DEF"),"comment",r.getString("REMARKS")));}return obj("columns",rows);
        }
        String quote=m.getIdentifierQuoteString().trim();if(quote.isEmpty())quote="\"";
        String target=(schema.isEmpty()?"":quote+schema.replace(quote,quote+quote)+quote+".")+quote+table.replace(quote,quote+quote)+quote;
        return query(c,"SELECT * FROM "+target,n.path("limit").asInt(100),n.path("offset").asInt(0));
      }
      if(action.equals("query"))return query(c,str(n,"sql"),n.path("limit").asInt(100),0);
      if(action.equals("write")) {
        c.setAutoCommit(false);
        try(Statement s=c.createStatement()){s.setQueryTimeout(20);int count=s.executeUpdate(str(n,"sql"));if(count>1000){c.rollback();throw new SQLException("Affected limit exceeded");}c.commit();return obj("affectedRows",count,"ok",true);}
        catch(Exception error){try{c.rollback();}catch(Exception ignored){}throw error;}
      }
      throw new IllegalArgumentException("Unknown action");
    }
  }
  static Object query(Connection c,String sql,int requested,int offset) throws Exception {
    int limit=Math.max(1,Math.min(200,requested));offset=Math.max(0,Math.min(5000,offset));
    try{c.setReadOnly(true);}catch(SQLException ignored){}c.setAutoCommit(false);
    try(Statement s=c.createStatement()) {
      s.setQueryTimeout(20);s.setMaxRows(offset+limit+1);
      try(ResultSet r=s.executeQuery(sql)) {
        ResultSetMetaData m=r.getMetaData();List<String> columns=new ArrayList<>();for(int i=1;i<=Math.min(100,m.getColumnCount());i++)columns.add(m.getColumnLabel(i));
        List<Object> rows=new ArrayList<>();int skipped=0;boolean more=false;
        while(r.next()){if(skipped++<offset)continue;if(rows.size()>=limit){more=true;break;}List<Object> row=new ArrayList<>();for(int i=1;i<=columns.size();i++)row.add(cell(r.getObject(i)));rows.add(row);}
        return obj("columns",columns,"rows",rows,"offset",offset,"hasMore",more,"limited",true);
      } finally {c.rollback();}
    }
  }
}
