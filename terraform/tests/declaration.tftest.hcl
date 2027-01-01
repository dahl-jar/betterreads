run "should_accept_the_declared_variables" {
  command = plan

  assert {
    condition     = output.variables["DB_PASSWORD"].readers["postgres"] == { name = "POSTGRES_PASSWORD", environments = tolist(["dev", "production"]) }
    error_message = "postgres reader of DB_PASSWORD is wrong"
  }

  assert {
    condition = {
      for k, v in output.variables : k => v.readers["go-auth"]
      if contains(keys(v.readers), "go-auth")
      } == {
      DB_APP_PASSWORD = { name = "DB_APP_PASSWORD", environments = tolist(["dev", "production"]) }
      JWT_SECRET      = { name = "JWT_SECRET", environments = tolist(["dev", "production"]) }
      RESEND_API_KEY  = { name = "RESEND_API_KEY", environments = tolist(["dev", "production"]) }
      TOKEN_SEAL_KEY  = { name = "TOKEN_SEAL_KEY", environments = tolist(["dev", "production"]) }
    }
    error_message = "go-auth must read only DB_APP_PASSWORD, JWT_SECRET, RESEND_API_KEY and TOKEN_SEAL_KEY in dev and production"
  }

  assert {
    condition = (
      output.variables["RESEND_API_KEY"].kind == "secret" &&
      keys(output.variables["RESEND_API_KEY"].readers) == tolist(["app", "go-auth"]) &&
      output.variables["RESEND_API_KEY"].readers["app"] == { name = "RESEND_API_KEY", environments = tolist(["dev", "production"]) }
    )
    error_message = "only app and go-auth must read RESEND_API_KEY in dev and production"
  }

  assert {
    condition = try(
      output.variables["TOKEN_SEAL_KEY"].kind == "secret" &&
      keys(output.variables["TOKEN_SEAL_KEY"].readers) == tolist(["go-auth"]),
      false
    )
    error_message = "only go-auth must read TOKEN_SEAL_KEY"
  }

  assert {
    condition     = length(output.variables) == 16
    error_message = "the declaration does not hold 16 entries"
  }

  assert {
    condition = alltrue([
      for k, v in output.variables : alltrue([
        for w in ["postgres-exporter", "postgres-backup"] :
        !contains(keys(v.readers), w) || v.readers[w].environments == tolist(["production"])
      ])
    ])
    error_message = "a production-only workload reads outside production"
  }
}

run "should_fail_when_environment_is_unknown" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["prod"], readers = { app = { name = "BAD", environments = ["prod"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_entry_has_no_environment" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "setting", environments = [] },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_secret_has_no_reader" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["dev"] },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_reader_is_outside_entry_environments" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["production"], readers = { app = { name = "BAD", environments = ["dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_workload_is_unknown" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["dev"], readers = { postgress = { name = "BAD", environments = ["dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_kind_is_unknown" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secrets", environments = ["dev"], readers = { app = { name = "BAD", environments = ["dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_shared_has_another_environment" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["shared", "dev"], readers = { app = { name = "BAD", environments = ["shared", "dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_accept_setting_without_reader" {
  command = plan

  variables {
    declaration = [
      { name = "SETTING", kind = "setting", environments = ["shared"] },
    ]
  }

  assert {
    condition     = output.variables["SETTING"].kind == "setting"
    error_message = "a setting without a reader is not declared"
  }
}

run "should_fail_when_name_has_invalid_characters" {
  command = plan

  variables {
    declaration = [
      { name = "BAD*", kind = "secret", environments = ["dev"], readers = { app = { name = "BAD", environments = ["dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_reader_name_has_invalid_characters" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["dev"], readers = { app = { name = "BAD*", environments = ["dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_reader_has_no_environment" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["dev"], readers = { app = { name = "BAD", environments = [] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_environment_is_listed_twice" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["dev", "dev"], readers = { app = { name = "BAD", environments = ["dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}

run "should_fail_when_reader_environment_is_listed_twice" {
  command = plan

  variables {
    declaration = [
      { name = "BAD", kind = "secret", environments = ["dev"], readers = { app = { name = "BAD", environments = ["dev", "dev"] } } },
    ]
  }

  expect_failures = [var.declaration]
}
