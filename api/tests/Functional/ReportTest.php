<?php

declare(strict_types=1);

namespace App\Tests\Functional;

use App\Repository\InstallReportRepository;
use Symfony\Bundle\FrameworkBundle\Console\Application;
use Symfony\Component\Clock\Test\ClockSensitiveTrait;
use Symfony\Component\Console\Tester\CommandTester;

final class ReportTest extends ApiTestCase
{
    use ClockSensitiveTrait;

    private const array REPORT = [
        'packageName' => 'com.callmetrinity.fuoco',
        'appVersion' => 'v3.1.0-beta.1',
        'error' => 'conflict',
        'detail' => 'INSTALL_FAILED_UPDATE_INCOMPATIBLE',
        'deviceModel' => 'samsung SM-S911U1',
        'androidApi' => 37,
        'storeVersion' => '1.2.0',
    ];

    public function testAReportNeedsNoAccountAndWarnsTheOwner(): void
    {
        self::assertSame(204, $this->report());

        $reports = $this->repository()->findAll();
        self::assertCount(1, $reports);
        self::assertSame('conflict', $reports[0]->getError());
        $email = $this->lastEmail();
        self::assertStringContainsString('com.callmetrinity.fuoco v3.1.0-beta.1', (string) $email->getSubject());
        self::assertEmailTextBodyContains($email, 'samsung SM-S911U1');
    }

    public function testTheSameProblemSendsOnlyOneEmail(): void
    {
        $this->report();
        $this->report(['deviceModel' => 'Google Pixel 9']);
        self::assertEmailCount(1);
        $this->report(['error' => 'incompatible']);
        self::assertEmailCount(2);
        self::assertSame(3, $this->repository()->count());
    }

    public function testInvalidReportsAreRefused(): void
    {
        self::assertSame(422, $this->report(['packageName' => 'pas un paquet']));
        self::assertSame(422, $this->report(['appVersion' => "1.0\nBcc: x@example.com"]));
        self::assertSame(422, $this->report(['error' => '<b>']));
        self::assertSame(422, $this->report(['detail' => str_repeat('a', 501)]));
        self::assertSame(422, $this->report(['androidApi' => 0]));
        self::assertSame(0, $this->repository()->count());
    }

    public function testReportsAreLimitedPerIp(): void
    {
        for ($i = 0; $i < 10; ++$i) {
            self::assertSame(204, $this->report());
        }
        self::assertSame(429, $this->report());
        self::assertSame(10, $this->repository()->count());
    }

    public function testOldReportsAreErased(): void
    {
        self::mockTime('-181 days');
        $this->report();
        self::mockTime('+181 days');
        $this->report(['error' => 'incompatible']);

        $reports = $this->repository()->findAll();
        self::assertCount(1, $reports);
        self::assertSame('incompatible', $reports[0]->getError());
    }

    public function testTheCommandListsReportsWithoutControlCharacters(): void
    {
        $this->report(['detail' => "rouge \x1b[31m <error>faux</error>"]);
        self::assertInstanceOf(\Symfony\Component\HttpKernel\KernelInterface::class, self::$kernel);
        $tester = new CommandTester((new Application(self::$kernel))->find('app:reports'));
        $tester->execute([]);
        $tester->assertCommandIsSuccessful();
        self::assertStringContainsString('com.callmetrinity.fuoco', $tester->getDisplay());
        self::assertStringContainsString('<error>faux</error>', $tester->getDisplay());
        self::assertStringNotContainsString("\x1b", $tester->getDisplay());
    }

    /**
     * @param array<string, mixed> $changes
     */
    private function report(array $changes = []): int
    {
        return $this->call('POST', '/v1/reports', [...self::REPORT, ...$changes]);
    }

    private function repository(): InstallReportRepository
    {
        return self::getContainer()->get(InstallReportRepository::class);
    }
}
