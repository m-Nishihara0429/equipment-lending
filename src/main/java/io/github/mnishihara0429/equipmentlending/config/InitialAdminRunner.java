package io.github.mnishihara0429.equipmentlending.config;

import io.github.mnishihara0429.equipmentlending.service.InitialAdminService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * アプリの起動が終わった直後に1回だけ呼ばれ、最初の管理者を作る。
 * 処理の中身は InitialAdminService にある（起動のきっかけと業務ロジックを分ける）。
 */
@Component
public class InitialAdminRunner implements ApplicationRunner {

    private final InitialAdminService initialAdminService;

    public InitialAdminRunner(InitialAdminService initialAdminService) {
        this.initialAdminService = initialAdminService;
    }

    @Override
    public void run(ApplicationArguments args) {
        initialAdminService.createIfNoAdmin();
    }
}
