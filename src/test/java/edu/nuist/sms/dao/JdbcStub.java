package edu.nuist.sms.dao;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;

public final class JdbcStub implements ConnectionProvider {
    private final Queue<Response> responses = new ArrayDeque<>();
    private final List<Call> calls = new ArrayList<>();
    private final List<String> closedResources = new ArrayList<>();
    private final List<String> transactions = new ArrayList<>();
    private int openCount;

    public void rows(List<Map<String, Object>> rows) {
        responses.add(new Response(rows, 0, null));
    }

    public void updateCount(int count) {
        responses.add(new Response(List.of(), count, null));
    }

    public void failWith(SQLException failure) {
        responses.add(new Response(List.of(), 0, failure));
    }

    public int openCount() {
        return openCount;
    }

    public List<Call> calls() {
        return List.copyOf(calls);
    }

    public List<String> closedResources() {
        return List.copyOf(closedResources);
    }

    public List<String> transactions() {
        return List.copyOf(transactions);
    }

    @Override
    public Connection open() {
        openCount++;
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "prepareStatement" -> prepare((String) arguments[0]);
                    case "setTransactionIsolation", "setAutoCommit", "commit", "rollback" -> {
                        transactions.add(method.getName());
                        yield null;
                    }
                    case "close" -> close("connection");
                    default -> throw new AssertionError("Unexpected JDBC call: " + method);
                });
    }

    private PreparedStatement prepare(String sql) {
        Response response = responses.remove();
        Map<Integer, Object> parameters = new HashMap<>();
        calls.add(new Call(sql.replaceAll("\\s+", " ").strip(), parameters));
        return (PreparedStatement) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{PreparedStatement.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "setString", "setLong", "setBoolean", "setBigDecimal" ->
                            parameters.put((Integer) arguments[0], arguments[1]);
                    case "setNull" -> parameters.put((Integer) arguments[0], null);
                    case "executeQuery" -> {
                        throwIfFailed(response);
                        yield resultSet(response.rows().iterator());
                    }
                    case "executeUpdate" -> {
                        throwIfFailed(response);
                        yield response.updateCount();
                    }
                    case "close" -> close("statement");
                    default -> throw new AssertionError("Unexpected JDBC call: " + method);
                });
    }

    private ResultSet resultSet(Iterator<Map<String, Object>> rows) {
        return (ResultSet) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ResultSet.class}, new java.lang.reflect.InvocationHandler() {
                    private Map<String, Object> current;

                    @Override
                    public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] arguments) {
                        return switch (method.getName()) {
                            case "next" -> {
                                current = rows.hasNext() ? rows.next() : null;
                                yield current != null;
                            }
                            case "getLong", "getString", "getObject", "getBoolean", "getBigDecimal" ->
                                    current.get(arguments[0]);
                            case "close" -> close("result set");
                            default -> throw new AssertionError("Unexpected JDBC call: " + method);
                        };
                    }
                });
    }

    private Object close(String resource) {
        closedResources.add(resource);
        return null;
    }

    private static void throwIfFailed(Response response) throws SQLException {
        if (response.failure() != null) {
            throw response.failure();
        }
    }

    public record Call(String sql, Map<Integer, Object> parameters) {
    }

    private record Response(List<Map<String, Object>> rows, int updateCount, SQLException failure) {
    }
}
