package io.github.mnishihara0429.equipmentlending.service;

/**
 * 画面を開いてから保存するまでの間に、他の人が同じデータを更新していた（楽観ロック。NF-32）。
 * 後から保存した方をエラーにし、最新の内容を見てから入力し直してもらう。
 */
public class ConcurrentUpdateException extends RuntimeException {

    public ConcurrentUpdateException() {
        super("他の管理者がこのデータを先に更新しました。最新の内容を表示しているので、もう一度入力してください");
    }
}
