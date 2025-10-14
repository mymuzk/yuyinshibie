package com.capswriter;

import com.capswriter.client.CapsWriterClient;
import com.capswriter.server.CapsWriterServer;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 * CapsWriter Offline 主入口类
 * 支持启动服务端或客户端模式
 */
@Command(name = "capswriter", mixinStandardHelpOptions = true, version = "1.0.0",
        description = "CapsWriter Offline - 离线语音识别和字幕生成工具")
public class CapsWriterOffline implements Runnable {

    @Option(names = {"-s", "--server"}, description = "启动服务端模式")
    private boolean serverMode = false;

    @Option(names = {"-c", "--client"}, description = "启动客户端模式")
    private boolean clientMode = false;

    @Option(names = {"-p", "--port"}, description = "服务端端口 (默认: 6016)")
    private int port = 6016;

    @Option(names = {"-h", "--host"}, description = "服务端地址 (默认: 127.0.0.1)")
    private String host = "127.0.0.1";

    public static void main(String[] args) {
        int exitCode = new CommandLine(new CapsWriterOffline()).execute(args);
        System.exit(exitCode);
    }

    @Override
    public void run() {
        if (serverMode) {
            System.out.println("启动 CapsWriter 服务端...");
            CapsWriterServer.main(new String[]{String.valueOf(port)});
        } else if (clientMode) {
            System.out.println("启动 CapsWriter 客户端...");
            CapsWriterClient.main(new String[]{host, String.valueOf(port)});
        } else {
            // 默认启动客户端
            System.out.println("启动 CapsWriter 客户端 (默认模式)...");
            CapsWriterClient.main(new String[]{host, String.valueOf(port)});
        }
    }
}
