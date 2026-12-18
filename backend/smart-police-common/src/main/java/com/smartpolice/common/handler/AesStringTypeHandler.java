package com.smartpolice.common.handler;

import com.smartpolice.common.util.AesUtils;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 敏感字段的 MyBatis 类型处理器：写入时加密，读取时解密。
 *
 * <p>使用方式：实体上 {@code @TableName(autoResultMap = true)}，
 * 字段上 {@code @TableField(typeHandler = AesStringTypeHandler.class)}。</p>
 *
 * <p>注意：加密列不能直接用于等值查询，查询请使用对应的 {@code *_hash} 摘要列。</p>
 */
@MappedTypes(String.class)
public class AesStringTypeHandler extends BaseTypeHandler<String> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType)
            throws SQLException {
        ps.setString(i, AesUtils.encrypt(parameter));
    }

    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return AesUtils.decrypt(rs.getString(columnName));
    }

    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return AesUtils.decrypt(rs.getString(columnIndex));
    }

    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return AesUtils.decrypt(cs.getString(columnIndex));
    }
}
