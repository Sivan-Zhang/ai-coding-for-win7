package internal.codewise;
import java.io.*;
import java.nio.file.*;
import org.tmatesoft.svn.core.*;
import org.tmatesoft.svn.core.io.SVNRepositoryFactory;
import org.tmatesoft.svn.core.internal.io.fs.FSRepositoryFactory;
import org.tmatesoft.svn.core.wc.*;
/** Test-only local repository; no production route exposes this class. */
public class SvnFixture {
  public static void main(String[] args) throws Exception {
    FSRepositoryFactory.setup();File repository=new File(args[0]),source=new File(args[1]);source.mkdirs();Files.write(new File(source,"模板说明.txt").toPath(),"数字东安测试模板".getBytes("UTF-8"));
    SVNURL url=SVNRepositoryFactory.createLocalRepository(repository,true,false);SVNClientManager manager=SVNClientManager.newInstance();try{manager.getCommitClient().doImport(source,url,"fixture",true);}finally{manager.dispose();}System.out.println(url.toString());
  }
}
