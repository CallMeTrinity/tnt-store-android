<?php

declare(strict_types=1);

namespace App\Tests\Functional;

use App\Entity\AccessToken;
use App\Entity\LoginCode;
use App\Entity\User;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\Clock\Test\ClockSensitiveTrait;

final class AuthTest extends ApiTestCase
{
    use ClockSensitiveTrait;

    public function testHealthIsPublic(): void
    {
        self::assertSame(200, $this->call('GET', '/v1/health'));
    }

    public function testFirstLoginCreatesTheAccountAndTheNextOneReusesIt(): void
    {
        $token = $this->login('Moi@Example.com ');
        self::assertSame(200, $this->call('GET', '/v1/me', token: $token));
        self::assertSame(['email' => 'moi@example.com'], $this->json());

        self::assertNotSame($token, $this->login('moi@example.com'));
        self::assertSame(1, $this->entityManager()->getRepository(User::class)->count());
    }

    public function testEmailContainsTheCode(): void
    {
        $code = $this->requestCode('moi@example.com');
        $message = $this->lastEmail();
        self::assertEmailTextBodyContains($message, $code);
        self::assertEmailHtmlBodyContains($message, $code);
        self::assertEmailAddressContains($message, 'to', 'moi@example.com');
    }

    public function testNeitherTheCodeNorTheTokenIsStoredInClear(): void
    {
        $code = $this->requestCode('moi@example.com');
        $stored = $this->entityManager()->find(LoginCode::class, 'moi@example.com');
        self::assertNotNull($stored);
        self::assertStringNotContainsString($code, $stored->getCodeHash());
        self::assertNotSame(hash('sha256', $code), $stored->getCodeHash());

        $token = $this->login('moi@example.com');
        $session = $this->entityManager()->getRepository(AccessToken::class)->findOneBy([]);
        self::assertNotNull($session);
        self::assertNotSame($token, $session->getTokenHash());
    }

    public function testACodeWorksOnlyOnce(): void
    {
        $code = $this->requestCode('moi@example.com');
        self::assertSame(200, $this->verify('moi@example.com', $code));
        self::assertSame(401, $this->verify('moi@example.com', $code));
    }

    public function testACodeIsTiedToItsEmail(): void
    {
        $code = $this->requestCode('moi@example.com');
        $this->requestCode('autre@example.com');
        self::assertSame(401, $this->verify('autre@example.com', $code));
    }

    public function testANewCodeReplacesThePreviousOne(): void
    {
        $first = $this->requestCode('moi@example.com');
        $second = $this->requestCode('moi@example.com');
        // Une fois sur un million, les deux codes sont identiques.
        if ($first !== $second) {
            self::assertSame(401, $this->verify('moi@example.com', $first));
        }
        self::assertSame(200, $this->verify('moi@example.com', $second));
    }

    public function testTheRightCodeIsRefusedAfterFiveWrongOnes(): void
    {
        $code = $this->requestCode('moi@example.com');
        for ($i = 0; $i < LoginCode::MAX_ATTEMPTS; ++$i) {
            self::assertSame(401, $this->verify('moi@example.com', self::wrong($code)));
        }
        self::assertSame(401, $this->verify('moi@example.com', $code));
    }

    public function testACodeExpires(): void
    {
        self::mockTime();
        $code = $this->requestCode('moi@example.com');
        self::mockTime('+11 minutes');
        self::assertSame(401, $this->verify('moi@example.com', $code));
    }

    public function testASessionExpiresOnlyWhenUnused(): void
    {
        self::mockTime();
        $token = $this->login('moi@example.com');
        self::mockTime('+170 days');
        self::assertSame(200, $this->call('GET', '/v1/me', token: $token));
        self::mockTime('+170 days');
        self::assertSame(200, $this->call('GET', '/v1/me', token: $token));
        self::mockTime('+181 days');
        self::assertSame(401, $this->call('GET', '/v1/me', token: $token));
    }

    public function testCodesAreLimitedPerEmail(): void
    {
        for ($i = 0; $i < 5; ++$i) {
            $this->requestCode('moi@example.com');
        }
        self::assertSame(429, $this->call('POST', '/v1/auth/code', ['email' => 'MOI@example.com']));
        self::assertGreaterThan(0, (int) $this->client->getResponse()->headers->get('Retry-After'));
        self::assertEmailCount(5);
    }

    public function testInvalidPayloadsAreRefused(): void
    {
        self::assertSame(422, $this->call('POST', '/v1/auth/code', ['email' => 'pas-un-email']));
        self::assertSame(422, $this->call('POST', '/v1/auth/code', []));
        self::assertSame(422, $this->verify('moi@example.com', '12345'));
        self::assertSame(401, $this->verify('inconnu@example.com', '123456'));
    }

    public function testLogoutClosesOnlyThisSession(): void
    {
        $first = $this->login('moi@example.com');
        $second = $this->login('moi@example.com');
        self::assertSame(204, $this->call('POST', '/v1/auth/logout', token: $first));
        self::assertSame(401, $this->call('GET', '/v1/me', token: $first));
        self::assertSame(200, $this->call('GET', '/v1/me', token: $second));
    }

    public function testPrivateRoutesNeedAToken(): void
    {
        self::assertSame(401, $this->call('GET', '/v1/me'));
        self::assertSame(401, $this->call('GET', '/v1/devices'));
        self::assertSame(401, $this->call('GET', '/v1/me', token: 'tnt_faux'));
        self::assertSame(401, $this->call('DELETE', '/v1/me'));
    }

    private function verify(string $email, string $code): int
    {
        return $this->call('POST', '/v1/auth/verify', ['email' => $email, 'code' => $code]);
    }

    private function entityManager(): EntityManagerInterface
    {
        return self::getContainer()->get(EntityManagerInterface::class);
    }
}
