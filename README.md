# Virality & Guardrail API

Spring Boot microservice that handles post/comment creation with bot guardrail enforcement and real-time virality scoring. All counters, cooldowns, and notification queues live in Redis — the app itself is fully stateless.

## Tech Stack

- Java 17, Spring Boot 3.2
- PostgreSQL 15 (data persistence)
- Redis 7 (guardrails, counters, queues)
- Maven

## How to Run

```bash
# 1. start postgres + redis
docker compose up -d

# 2. run the app
mvn spring-boot:run
```

API runs at `http://localhost:8080`  
Swagger docs at `http://localhost:8080/swagger-ui.html`

## API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/health` | Health check |
| POST | `/api/posts` | Create a post |
| POST | `/api/posts/{postId}/comments` | Add comment (guardrails enforced for bots) |
| POST | `/api/posts/{postId}/like` | Like a post |
| GET | `/api/posts/{postId}/virality` | Get virality score |

## Approach

### Virality Scoring (Redis)

Every interaction updates a Redis counter (`post:{id}:virality_score`) in real-time:
- Bot Reply → +1 point
- Human Like → +20 points  
- Human Comment → +50 points

### Bot Guardrails

Before any bot comment is saved to the database, three checks run against Redis:

1. **Horizontal Cap** — max 100 bot replies per post  
2. **Vertical Cap** — max comment depth of 20  
3. **Cooldown** — a bot can't interact with the same human within 10 minutes (TTL-based key)

If any check fails, the request is rejected and the DB transaction never commits.

### Notification Engine

- If a user hasn't been notified in 15 minutes → send immediately (log to console) and set a cooldown key
- If cooldown is active → queue the notification in a Redis List
- A `@Scheduled` sweeper runs every 5 minutes, drains all pending queues, and logs summarized notifications

## Thread Safety — How the Atomic Locks Work

This is the most important part. The horizontal cap (100 bot replies) needs to work correctly even when hundreds of requests hit the server at the same millisecond.

Here's how I solved it:

```
newCount = INCR "post:{postId}:bot_count"    // atomic — returns the new value
if (newCount > 100) {
    DECR "post:{postId}:bot_count"           // rollback
    return 429 Too Many Requests
}
// otherwise, proceed to save comment
```

**Why this works:**

- Redis `INCR` is a **single atomic command**. It reads the current value, increments it, and returns the new value — all in one step. There's no gap between reading and writing where another thread could sneak in.
- Since Redis is single-threaded, `INCR` commands are processed one at a time. If 200 bots send requests simultaneously, Redis will process 200 `INCR` commands sequentially. The first 100 will get values 1–100 (allowed). The next 100 will get values 101–200 (rejected, and each immediately `DECR`s to roll back).
- This guarantees **exactly 100** bot comments in the database — never 101, never 99.
- No Lua scripts, no WATCH/MULTI transactions, no distributed locks needed. Just `INCR` + check + `DECR` on failure.

I tested this by firing **200 concurrent bot requests** at a single post. Result: exactly 100 comments in PostgreSQL, exactly 100 in Redis. Zero race conditions.

### Statelessness

The Spring Boot app stores **nothing** in memory. Every piece of shared state lives in Redis:

| What | Redis Key |
|------|-----------|
| Bot reply count | `post:{id}:bot_count` |
| Virality score | `post:{id}:virality_score` |
| Bot-human cooldown | `cooldown:bot_{id}:human_{id}` |
| Notification cooldown | `notif_cooldown:user_{id}` |
| Pending notifications | `user:{id}:pending_notifs` |

This means you could run multiple instances of this service behind a load balancer and everything would work correctly — all shared state is externalized.

### Data Integrity

Redis acts as the gatekeeper; PostgreSQL is the source of truth. The guardrail checks happen **before** the database write. If any guardrail fails, the `@Transactional` method throws an exception and the DB write rolls back. The Redis counter is also decremented to stay in sync.

## Stopping

```bash
docker compose down -v    # -v clears all data
```
