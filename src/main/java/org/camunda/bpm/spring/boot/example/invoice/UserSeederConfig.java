package org.camunda.bpm.spring.boot.example.invoice;

import org.camunda.bpm.engine.IdentityService;
import org.camunda.bpm.engine.identity.Group;
import org.camunda.bpm.engine.identity.User;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class UserSeederConfig {

  private final IdentityService id;

  public UserSeederConfig(IdentityService id) {
    this.id = id;
  }

  @Bean
  public ApplicationRunner seedUsers() {
    return args -> {
      // ここで好きなだけ追加
      createUserWithGroup("alice", "alice", "Alice", "Watanabe", "alice@example.com", "camunda-admin");
      createUserWithGroup("bob",   "bob",   "Bob",   "Sato",     "bob@example.com",   "accounting");
    };
  }

  private void createUserWithGroup(
      String userId, String password, String firstName, String lastName, String email, String groupId) {

    // ユーザー作成（なければ）
    if (id.createUserQuery().userId(userId).count() == 0) {
      User u = id.newUser(userId);
      u.setFirstName(firstName);
      u.setLastName(lastName);
      u.setEmail(email);
      u.setPassword(password); // 平文でOK（Camunda側でハッシュ化）
      id.saveUser(u);
    }

    // グループ作成（なければ）
    ensureGroup(groupId, groupId, "WORKFLOW");

    // メンバーシップ存在チェック（← createMembershipQuery は存在しない）
    boolean membershipExists = id.createUserQuery()
        .userId(userId)
        .memberOfGroup(groupId)
        .count() > 0;

    if (!membershipExists) {
      id.createMembership(userId, groupId);
    }
  }

  private void ensureGroup(String groupId, String name, String type) {
    if (id.createGroupQuery().groupId(groupId).count() == 0) {
      Group g = id.newGroup(groupId);
      g.setName(name);
      g.setType(type);
      id.saveGroup(g);
    }
  }
}
