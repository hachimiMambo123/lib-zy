package com.twd.doccenter.common.tx;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事务提交后执行的辅助入口。
 *
 * <p>用于「数据库写完之后才能做、回滚了就不该做」的副作用，典型是清登录会话：
 * 在事务内清会话，一旦后续步骤报错回滚，用户会被无缘无故踢下线；
 * 放到提交后执行，语义才与「数据真的改了，所以旧会话必须失效」一致。
 *
 * <p>当前线程没有事务时直接执行，调用方不必判断。
 */
public final class AfterCommit {

    private AfterCommit() {
    }

    public static void run(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
            return;
        }
        action.run();
    }
}
