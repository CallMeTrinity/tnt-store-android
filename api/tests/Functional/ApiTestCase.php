<?php

declare(strict_types=1);

namespace App\Tests\Functional;

use Symfony\Bundle\FrameworkBundle\KernelBrowser;
use Symfony\Bundle\FrameworkBundle\Test\WebTestCase;
use Symfony\Component\Mime\Email;

abstract class ApiTestCase extends WebTestCase
{
    protected KernelBrowser $client;

    protected function setUp(): void
    {
        $this->client = static::createClient();
        // Les compteurs du limiteur vivent dans le cache, que DAMA ne remet pas à zéro.
        static::getContainer()->get('cache.rate_limiter')->clear();
    }

    /**
     * @param array<string, mixed>|null $body
     */
    protected function call(string $method, string $uri, ?array $body = null, ?string $token = null): int
    {
        $server = ['CONTENT_TYPE' => 'application/json'];
        if (null !== $token) {
            $server['HTTP_AUTHORIZATION'] = 'Bearer '.$token;
        }
        $this->client->request($method, $uri, server: $server, content: null === $body ? null : json_encode($body, \JSON_THROW_ON_ERROR));

        return $this->client->getResponse()->getStatusCode();
    }

    /**
     * @return array<mixed>
     */
    protected function json(): array
    {
        $data = json_decode((string) $this->client->getResponse()->getContent(), true, flags: \JSON_THROW_ON_ERROR);
        self::assertIsArray($data);

        return $data;
    }

    protected function requestCode(string $email): string
    {
        self::assertSame(204, $this->call('POST', '/v1/auth/code', ['email' => $email]));
        $message = $this->lastEmail();
        self::assertSame(1, preg_match('/^\d{6}/', (string) $message->getSubject(), $matches));

        return $matches[0];
    }

    /** Les emails s'accumulent pendant un test : c'est le dernier qui compte. */
    protected function lastEmail(): Email
    {
        $messages = self::getMailerMessages();
        $message = end($messages);
        self::assertInstanceOf(Email::class, $message);

        return $message;
    }

    protected function login(string $email): string
    {
        $code = $this->requestCode($email);
        self::assertSame(200, $this->call('POST', '/v1/auth/verify', ['email' => $email, 'code' => $code]));
        $token = $this->json()['token'];
        self::assertIsString($token);

        return $token;
    }

    /** Un code différent du bon, à coup sûr. */
    protected static function wrong(string $code): string
    {
        return '000000' === $code ? '000001' : '000000';
    }
}
