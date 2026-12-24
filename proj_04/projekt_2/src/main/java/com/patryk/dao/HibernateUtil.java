package com.patryk.dao;

import java.util.Properties;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

/** Tworzy SessionFactory: kosztowny obiekt, jeden na całą aplikację. */
public final class HibernateUtil {

    private HibernateUtil() {
    }

    public static SessionFactory createSessionFactory() {
        return createSessionFactory(new Properties());
    }

    /** @param overrides ustawienia nadpisujące hibernate.cfg.xml (np. baza w pamięci w testach) */
    public static SessionFactory createSessionFactory(Properties overrides) {
        return new Configuration()
                .configure()
                .addProperties(overrides)
                .buildSessionFactory();
    }
}
