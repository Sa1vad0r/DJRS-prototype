package com.djrs.model;

import com.djrs.io.RewindDao;

import java.util.ArrayList;

public class UserSession {
    private static UserSession instance = null;
    private User currentUser;
    private ArrayList<Rewind> userRewinds;
    private RewindDao rewindDao;
    private String filePath;

    private UserSession(User currentUser) {
        this.currentUser = currentUser;
        userRewinds = new ArrayList<>();
        filePath = getFilePath();
        rewindDao = new RewindDao();
    }

    public static synchronized UserSession getInstance() {
        if (instance == null) {
            instance = new UserSession(new User());
        }
        return instance;
    }

    public ArrayList<Rewind> getUserRewinds() {
        int userId = Integer.parseInt(currentUser.getUserID());
        return rewindDao.findByUser(userId);
    }

    public void addRewind(Rewind rewind) {
        userRewinds.add(rewind);
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    private String getFilePath() {
        return "data/Users/" + currentUser.getUserName();
    }
}
