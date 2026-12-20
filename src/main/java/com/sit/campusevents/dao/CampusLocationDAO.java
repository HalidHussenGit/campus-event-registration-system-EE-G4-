public List<String> getAllowedLocationTypes() {
        List<String> defaults = List.of("BUILDING", "FLOOR", "ROOM", "ROOFTOP", "AREA");
        String sql = """
                SELECT COLUMN_TYPE
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'campus_locations'
                  AND COLUMN_NAME = 'location_type'
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            if (rs.next()) {
                String colType = rs.getString("COLUMN_TYPE");
                List<String> parsed = new ArrayList<>();
                Matcher matcher = Pattern.compile("'([^']+)'").matcher(colType);
                while (matcher.find()) {
                    parsed.add(matcher.group(1));
                }
                if (!parsed.isEmpty()) {
                    return parsed;
                }
            }
        } catch (SQLException ignored) {
            // Fall back to baseline enum values if metadata query is unavailable
        }
        return defaults;
    }

    private CampusLocation mapLocation(ResultSet result) throws SQLException {
        long parentId = result.getLong("parent_location_id");
        Long parentLocationId = result.wasNull() ? null : parentId;
        Timestamp created = result.getTimestamp("created_at");

        return new CampusLocation(
                result.getLong("location_id"),
                parentLocationId,
                result.getString("location_name"),
                result.getString("location_type"),
                result.getString("parent_location_name"),
                result.getString("description"),
                result.getBoolean("is_active"),
                created == null ? null : created.toLocalDateTime(),
                result.getString("hierarchy_path")
        );
    }
}
