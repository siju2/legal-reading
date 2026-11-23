package com.example.project.security;
import jakarta.persistence.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.web.authentication.rememberme.*;
import java.time.Instant;
import java.util.Date;
@Repository
public class PersistentLoginRepository implements PersistentTokenRepository {
    @PersistenceContext private EntityManager em;
    // 자동 로그인 토큰은 재사용 공격을 줄이기 위해 새로 만들거나 다시 쓸 때마다 교체합니다.
    @Override @Transactional public void createNewToken(PersistentRememberMeToken token){
        em.createQuery("delete from PersistentLoginToken t where t.lastUsed < :cutoff").setParameter("cutoff",Instant.now().minusSeconds(14*24*60*60)).executeUpdate();
        var row=new PersistentLoginToken();row.series=token.getSeries();row.username=token.getUsername();row.token=token.getTokenValue();row.lastUsed=token.getDate().toInstant();em.persist(row);em.flush();
    }
    @Override @Transactional public void updateToken(String series,String token,Date used){
        var row=em.find(PersistentLoginToken.class,series);if(row==null)throw new org.springframework.dao.DataRetrievalFailureException("Remember-me token no longer exists");
        row.token=token;row.lastUsed=used.toInstant();em.flush();
    }
    @Override @Transactional(readOnly=true) public PersistentRememberMeToken getTokenForSeries(String series){
        // DB에는 토큰 문자열이 암호화되어 있으므로 JPA 변환기가 복호화한 값을 Spring Security에 돌려줍니다.
        var row=em.find(PersistentLoginToken.class,series);return row==null?null:new PersistentRememberMeToken(row.username,row.series,row.token,Date.from(row.lastUsed));
    }
    @Override @Transactional public void removeUserTokens(String username){em.createQuery("delete from PersistentLoginToken t where t.username=:user").setParameter("user",username).executeUpdate();}
}
