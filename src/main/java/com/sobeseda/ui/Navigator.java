package com.sobeseda.ui;

public interface Navigator {

    void dashboard();

    void library();

    void topic(long topicId);

    void interview(long interviewId);

    void history();

    void report(long interviewId);

    void newFullInterview();

    void toast(String message);
}
