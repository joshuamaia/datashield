import { BadRequestException, Injectable, PipeTransform } from '@nestjs/common';

/** Names and codes used in a path: letters, digits, hyphen, underscore and a dot between them. */
@Injectable()
export class SlugPipe implements PipeTransform<string, string> {
  transform(value: string): string {
    if (!/^[A-Za-z0-9_-]+(\.[A-Za-z0-9_-]+)*$/.test(value) || value.length > 80) throw new BadRequestException();
    return value;
  }
}
