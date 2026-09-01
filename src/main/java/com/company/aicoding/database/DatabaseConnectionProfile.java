package com.company.aicoding.database;

/**
 * User-facing database connection details.  JDBC remains the transport underneath, but the
 * ordinary Oracle and DM forms are assembled from familiar host/port fields rather than making
 * users compose a JDBC URL themselves.
 */
public final class DatabaseConnectionProfile {
    public enum Type {
        ORACLE_11G("Oracle 11g"),
        ORACLE_12C("Oracle 12c"),
        DAMENG_8("达梦 DM8"),
        H2_DEMO("本地演示库 H2"),
        CUSTOM("其他 / 自定义 JDBC");

        private final String displayName;

        Type(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private final Type type;
    private final String host;
    private final String port;
    private final String target;
    private final boolean oracleSid;
    private final String options;

    private DatabaseConnectionProfile(Type type, String host, String port, String target,
                                      boolean oracleSid, String options) {
        this.type = type;
        this.host = value(host);
        this.port = value(port);
        this.target = value(target);
        this.oracleSid = oracleSid;
        this.options = value(options);
    }

    public static DatabaseConnectionProfile of(Type type, String host, String port, String target,
                                               boolean oracleSid, String options) {
        return new DatabaseConnectionProfile(type == null ? Type.CUSTOM : type,
                host, port, target, oracleSid, options);
    }

    public static String defaultDriverClass(Type type) {
        if (type == Type.ORACLE_11G || type == Type.ORACLE_12C) {
            return "oracle.jdbc.OracleDriver";
        }
        if (type == Type.DAMENG_8) {
            return "dm.jdbc.driver.DmDriver";
        }
        if (type == Type.H2_DEMO) {
            return "org.h2.Driver";
        }
        return "";
    }

    public String buildJdbcUrl(String customJdbcUrl) {
        if (type == Type.CUSTOM || type == Type.H2_DEMO) {
            return value(customJdbcUrl);
        }
        if (type == Type.ORACLE_11G || type == Type.ORACLE_12C) {
            String address = oracleSid
                    ? "jdbc:oracle:thin:@" + host + ":" + port + ":" + target
                    : "jdbc:oracle:thin:@//" + host + ":" + port + "/" + target;
            return appendOptions(address, options);
        }
        return appendOptions("jdbc:dm://" + host + ":" + port, options);
    }

    public static DatabaseConnectionProfile fromStored(String driverClass, String jdbcUrl) {
        return fromStored("", driverClass, "", jdbcUrl);
    }

    public static DatabaseConnectionProfile fromStored(String storedType, String driverClass,
                                                        String driverJar, String jdbcUrl) {
        Type preferredType = parseType(storedType);
        if (preferredType == null) {
            String driverHint = (value(driverJar) + " " + value(driverClass)).toLowerCase(java.util.Locale.ENGLISH);
            if (driverHint.contains("ojdbc6") || driverHint.contains("oracle-11g")) {
                preferredType = Type.ORACLE_11G;
            } else if (driverHint.contains("ojdbc8") || driverHint.contains("oracle-12c")) {
                preferredType = Type.ORACLE_12C;
            }
        }
        String url = value(jdbcUrl);
        if (url.startsWith("jdbc:oracle:thin:@//")) {
            String value = url.substring("jdbc:oracle:thin:@//".length());
            String[] split = splitOptions(value);
            int slash = split[0].indexOf('/');
            int colon = slash < 0 ? -1 : split[0].lastIndexOf(':', slash);
            if (slash > 0 && colon > 0) {
                return of(oracleType(preferredType), split[0].substring(0, colon),
                        split[0].substring(colon + 1, slash), split[0].substring(slash + 1), false, split[1]);
            }
        }
        if (url.startsWith("jdbc:oracle:thin:@")) {
            String value = url.substring("jdbc:oracle:thin:@".length());
            String[] split = splitOptions(value);
            int lastColon = split[0].lastIndexOf(':');
            int previousColon = lastColon < 0 ? -1 : split[0].lastIndexOf(':', lastColon - 1);
            if (previousColon > 0 && lastColon > previousColon + 1) {
                return of(oracleType(preferredType), split[0].substring(0, previousColon),
                        split[0].substring(previousColon + 1, lastColon),
                        split[0].substring(lastColon + 1), true, split[1]);
            }
        }
        if (url.startsWith("jdbc:dm://")) {
            String value = url.substring("jdbc:dm://".length());
            String[] split = splitOptions(value);
            int colon = split[0].lastIndexOf(':');
            if (colon > 0 && colon < split[0].length() - 1) {
                return of(Type.DAMENG_8, split[0].substring(0, colon), split[0].substring(colon + 1),
                        "", false, split[1]);
            }
        }
        if (url.startsWith("jdbc:h2:")) {
            return of(Type.H2_DEMO, "", "", "", false, "");
        }
        // Respect a user-provided JDBC URL, even if the driver name happens to be familiar.
        return of(Type.CUSTOM, "", "", "", false, "");
    }

    private static Type oracleType(Type preferredType) {
        return preferredType == Type.ORACLE_11G ? Type.ORACLE_11G : Type.ORACLE_12C;
    }

    private static Type parseType(String value) {
        String clean = value(value);
        if (clean.length() == 0) {
            return null;
        }
        try {
            return Type.valueOf(clean.toUpperCase(java.util.Locale.ENGLISH));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static String appendOptions(String url, String options) {
        String clean = value(options);
        if (clean.length() == 0) {
            return url;
        }
        return url + (clean.charAt(0) == '?' ? clean : "?" + clean);
    }

    private static String[] splitOptions(String value) {
        int question = value.indexOf('?');
        return question < 0
                ? new String[]{value, ""}
                : new String[]{value.substring(0, question), value.substring(question + 1)};
    }

    private static String value(String text) {
        return text == null ? "" : text.trim();
    }

    public Type getType() {
        return type;
    }

    public String getHost() {
        return host;
    }

    public String getPort() {
        return port;
    }

    public String getTarget() {
        return target;
    }

    public boolean isOracleSid() {
        return oracleSid;
    }

    public String getOptions() {
        return options;
    }
}
