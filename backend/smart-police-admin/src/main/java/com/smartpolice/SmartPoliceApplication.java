package com.smartpolice;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * 智慧公安综合管理系统启动类。
 */
// 登录流程自行完成密码校验与失败锁定，不需要 Spring Security 的默认内存用户
@SpringBootApplication(scanBasePackages = "com.smartpolice", exclude = UserDetailsServiceAutoConfiguration.class)
@MapperScan("com.smartpolice.**.mapper")
public class SmartPoliceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartPoliceApplication.class, args);
    }
}
