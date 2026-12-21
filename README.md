![CI](https://github.com/divishakushwaha/TaskFlow_Backend/actions/workflows/ci.yml/badge.svg)

# TaskFlow - Stage 3 (users, JWT auth, task ownership)

Before the first run, clear old tasks (they have no owner):

    psql taskflow -c "TRUNCATE tasks RESTART IDENTITY;"

Run, then:

    # 1. register
    curl -i -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" -d '{"email":"a@test.com","password":"password123"}'

    # 2. login -> copy the token from the response
    curl -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"email":"a@test.com","password":"password123"}'

    # 3. use the token
    curl -i -X POST localhost:8080/api/tasks -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" -d '{"title":"My task","description":"hello"}'
    curl -i localhost:8080/api/tasks -H "Authorization: Bearer <TOKEN>"

    # 4. no token -> 401
    curl -i localhost:8080/api/tasks
