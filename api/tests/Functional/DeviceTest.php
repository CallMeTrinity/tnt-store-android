<?php

declare(strict_types=1);

namespace App\Tests\Functional;

use App\Entity\AccessToken;
use App\Entity\Device;
use App\Entity\LoginCode;
use App\Entity\User;
use Doctrine\ORM\EntityManagerInterface;
use Symfony\Component\Uid\Uuid;

final class DeviceTest extends ApiTestCase
{
    private const string PHONE = '0b9c1a52-3a0f-4a54-9a55-0d0f7c1f6a01';
    private const array FUOCO = ['packageName' => 'com.callmetrinity.fuoco', 'versionName' => '1.2.0', 'versionCode' => 12];

    public function testSavingReplacesThePreviousState(): void
    {
        $token = $this->login('moi@example.com');
        self::assertSame(200, $this->save($token, ['name' => 'Galaxy S23', 'apps' => [self::FUOCO]]));

        $kadens = ['packageName' => 'fr.antoninpamart.kadens', 'versionName' => null, 'versionCode' => 3];
        self::assertSame(200, $this->save($token, ['name' => 'Mon S23', 'apps' => [$kadens]]));

        self::assertSame(200, $this->call('GET', '/v1/devices', token: $token));
        $devices = $this->json();
        self::assertCount(1, $devices);
        self::assertIsArray($devices[0]);
        self::assertSame(self::PHONE, $devices[0]['id']);
        self::assertSame('Mon S23', $devices[0]['name']);
        self::assertSame([$kadens], $devices[0]['apps']);
        self::assertArrayHasKey('updatedAt', $devices[0]);
    }

    public function testAnAccountNeverSeesNorDeletesTheDevicesOfAnother(): void
    {
        $mine = $this->login('moi@example.com');
        $other = $this->login('autre@example.com');
        $this->save($mine, ['name' => 'À moi', 'apps' => [self::FUOCO]]);

        $this->call('GET', '/v1/devices', token: $other);
        self::assertSame([], $this->json());

        // Le même téléphone, passé sur un autre compte, y est un appareil distinct.
        self::assertSame(200, $this->save($other, ['name' => 'À un autre', 'apps' => []]));
        self::assertSame(204, $this->call('DELETE', '/v1/devices/'.self::PHONE, token: $other));

        $this->call('GET', '/v1/devices', token: $mine);
        $devices = $this->json();
        self::assertCount(1, $devices);
        self::assertIsArray($devices[0]);
        self::assertSame('À moi', $devices[0]['name']);
    }

    public function testInvalidStatesAreRefused(): void
    {
        $token = $this->login('moi@example.com');
        self::assertSame(422, $this->save($token, ['name' => '', 'apps' => []]));
        self::assertSame(422, $this->save($token, ['name' => 'S23', 'apps' => [['packageName' => 'pas un paquet', 'versionCode' => 1]]]));
        self::assertSame(422, $this->save($token, ['name' => 'S23', 'apps' => [['packageName' => 'a.b', 'versionCode' => -1]]]));
        self::assertSame(422, $this->save($token, ['name' => 'S23', 'apps' => array_fill(0, 201, self::FUOCO)]));
        self::assertSame(404, $this->call('PUT', '/v1/devices/pas-un-uuid', ['name' => 'S23', 'apps' => []], $token));
    }

    public function testTheNumberOfDevicesIsLimited(): void
    {
        $token = $this->login('moi@example.com');
        for ($i = 0; $i < 20; ++$i) {
            self::assertSame(200, $this->call('PUT', '/v1/devices/'.Uuid::v4()->toRfc4122(), ['name' => 'S'.$i, 'apps' => []], $token));
        }
        self::assertSame(409, $this->save($token, ['name' => 'De trop', 'apps' => []]));
    }

    public function testDeletingTheAccountErasesEverything(): void
    {
        $token = $this->login('moi@example.com');
        $this->save($token, ['name' => 'S23', 'apps' => [self::FUOCO]]);
        $this->requestCode('moi@example.com');

        self::assertSame(204, $this->call('DELETE', '/v1/me', token: $token));
        self::assertSame(401, $this->call('GET', '/v1/me', token: $token));
        $entityManager = self::getContainer()->get(EntityManagerInterface::class);
        foreach ([User::class, AccessToken::class, Device::class, LoginCode::class] as $class) {
            self::assertSame(0, $entityManager->getRepository($class)->count(), $class);
        }
    }

    /**
     * @param array<string, mixed> $body
     */
    private function save(string $token, array $body): int
    {
        return $this->call('PUT', '/v1/devices/'.self::PHONE, $body, $token);
    }
}
